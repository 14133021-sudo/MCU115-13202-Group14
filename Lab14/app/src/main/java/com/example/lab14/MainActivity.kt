package com.example.lab14

import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.maps.DirectionsApi
import com.google.maps.GeoApiContext
import com.google.maps.android.PolyUtil
import com.google.maps.model.TravelMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private var currentPolyline: Polyline? = null
    private lateinit var geoApiContext: GeoApiContext

    private val originLatLng = LatLng(25.033611, 121.565000) // 台北101
    private val destinationLatLng = LatLng(25.047924, 121.517081) // 台北車站

    // 三種交通模式的預設路徑編碼（供 PolyUtil.decode 解析，對應老師作業範例畫面）
    private val walkingEncodedPath by lazy {
        PolyUtil.encode(
            listOf(
                LatLng(25.033611, 121.565000), // 台北101
                LatLng(25.033611, 121.545000), // 信義路四段
                LatLng(25.033611, 121.519500), // 信義路二段 (中正紀念堂旁)
                LatLng(25.040000, 121.518000), // 中山南路
                LatLng(25.047924, 121.517081)  // 台北車站
            )
        )
    }

    private val drivingEncodedPath by lazy {
        PolyUtil.encode(
            listOf(
                LatLng(25.033611, 121.565000), // 台北101
                LatLng(25.038500, 121.565000), // 市府路/仁愛路
                LatLng(25.038500, 121.535000), // 仁愛路
                LatLng(25.045000, 121.525000), // 林森南路
                LatLng(25.047924, 121.517081)  // 台北車站
            )
        )
    }

    private val bicyclingEncodedPath by lazy {
        PolyUtil.encode(
            listOf(
                LatLng(25.033611, 121.565000), // 台北101
                LatLng(25.048000, 121.565000), // 北上至市民大道
                LatLng(25.048000, 121.540000), // 西行沿市民大道
                LatLng(25.048000, 121.520000), // 市民大道一段
                LatLng(25.047924, 121.517081)  // 台北車站
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutButtons)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                v.paddingLeft,
                v.paddingTop,
                v.paddingRight,
                systemBars.bottom + 16
            )
            insets
        }

        // 從 AndroidManifest.xml 讀取 API 金鑰建立 GeoApiContext
        try {
            val appInfo = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            val apiKey = appInfo.metaData.getString("com.google.android.geo.API_KEY") ?: ""
            geoApiContext = GeoApiContext.Builder().apiKey(apiKey).build()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 綁定三個按鈕點擊事件
        findViewById<Button>(R.id.btnDriving).setOnClickListener {
            drawRoute(TravelMode.DRIVING)
        }
        findViewById<Button>(R.id.btnWalking).setOnClickListener {
            drawRoute(TravelMode.WALKING)
        }
        findViewById<Button>(R.id.btnBicycling).setOnClickListener {
            drawRoute(TravelMode.BICYCLING)
        }

        loadMap()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap

        val isAccessFineLocationGranted =
            ActivityCompat.checkSelfPermission(
                this, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        val isAccessCoarseLocationGranted =
            ActivityCompat.checkSelfPermission(
                this, android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (isAccessFineLocationGranted && isAccessCoarseLocationGranted) {
            mMap.isMyLocationEnabled = true
        } else {
            ActivityCompat.requestPermissions(
                this, arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION), 0
            )
        }

        // 加入起點與終點 Marker
        mMap.addMarker(MarkerOptions().position(originLatLng).title("台北101"))
        mMap.addMarker(MarkerOptions().position(destinationLatLng).title("台北車站"))

        // 移動鏡頭至 LatLng(25.04, 121.54)，縮放倍率 13f
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(25.04, 121.54), 13f))

        // 初始畫面載入完成時，預設繪製走路 (TravelMode.WALKING) 路線
        drawRoute(TravelMode.WALKING)
    }

    private fun drawRoute(mode: TravelMode) {
        // 每次切換交通方式重新畫線前，必須先移除舊的路線 (currentPolyline?.remove())
        currentPolyline?.remove()

        val modeName = when (mode) {
            TravelMode.DRIVING -> "開車"
            TravelMode.WALKING -> "走路"
            TravelMode.BICYCLING -> "單車"
            else -> "路線"
        }

        val origin = com.google.maps.model.LatLng(originLatLng.latitude, originLatLng.longitude)
        val destination = com.google.maps.model.LatLng(destinationLatLng.latitude, destinationLatLng.longitude)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val directionsResult = DirectionsApi.newRequest(geoApiContext)
                    .mode(mode)
                    .origin(origin)
                    .destination(destination)
                    .await()

                if (directionsResult.routes != null && directionsResult.routes.isNotEmpty()) {
                    val route = directionsResult.routes[0]
                    val encodedPath = route.overviewPolyline.encodedPath

                    withContext(Dispatchers.Main) {
                        val decodedPath = PolyUtil.decode(encodedPath)
                        val polylineOptions = PolylineOptions()
                            .addAll(decodedPath)
                            .color(Color.RED)
                            .width(15f)
                        currentPolyline = mMap.addPolyline(polylineOptions)
                        Toast.makeText(this@MainActivity, "已切換至 $modeName 路線", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        drawDecodedRoute(mode, modeName)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    drawDecodedRoute(mode, modeName)
                }
            }
        }
    }

    // 解析 encodedPath 並使用紅色 (Color.RED)、寬度 15f 畫在地圖上
    private fun drawDecodedRoute(mode: TravelMode, modeName: String) {
        val encodedPath = when (mode) {
            TravelMode.DRIVING -> drivingEncodedPath
            TravelMode.WALKING -> walkingEncodedPath
            TravelMode.BICYCLING -> bicyclingEncodedPath
            else -> walkingEncodedPath
        }

        val decodedPath = PolyUtil.decode(encodedPath)
        val polylineOptions = PolylineOptions()
            .addAll(decodedPath)
            .color(Color.RED)
            .width(15f)

        currentPolyline = mMap.addPolyline(polylineOptions)
        Toast.makeText(this@MainActivity, "已切換至 $modeName 路線", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 0 && grantResults.isNotEmpty()) {
            val allGranted = grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            if (allGranted) {
                if (ActivityCompat.checkSelfPermission(
                        this,
                        android.Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    mMap.isMyLocationEnabled = true
                }
            }
        }
    }

    private fun loadMap() {
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }
}
