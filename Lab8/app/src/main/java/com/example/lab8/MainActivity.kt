package com.example.lab8

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var contactAdapter: ContactAdapter
    private val allContacts = ArrayList<Contact>()
    private val filteredContacts = ArrayList<Contact>()
    private var currentSearchQuery = ""

    // 接收新增聯絡人頁面的回傳資料
    private val startForResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result: ActivityResult ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intent = result.data
            val name = intent?.getStringExtra("name") ?: ""
            val phone = intent?.getStringExtra("phone") ?: ""
            val email = intent?.getStringExtra("email") ?: ""

            val newContact = Contact(
                id = System.currentTimeMillis().toString(),
                name = name,
                phone = phone,
                email = email
            )

            // 新增至主列表最頂部
            allContacts.add(0, newContact)

            // 即時更新過濾清單與畫面
            filterContacts(currentSearchQuery)
            findViewById<RecyclerView>(R.id.recyclerView).scrollToPosition(0)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // 載入 30 筆假資料
        allContacts.addAll(generateMockContacts())
        filteredContacts.addAll(allContacts)

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerView)
        val etSearch = findViewById<EditText>(R.id.etSearch)
        val btnAdd = findViewById<Button>(R.id.btnAdd)

        // 設定 RecyclerView layoutManager 與 adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        contactAdapter = ContactAdapter(filteredContacts) { contact, position ->
            // 點擊刪除鍵時，從主清單與過濾清單移除，並使用 notifyItemRemoved 更新
            allContacts.remove(contact)
            filteredContacts.removeAt(position)
            contactAdapter.notifyItemRemoved(position)
        }
        recyclerView.adapter = contactAdapter

        // 監聽搜尋列文字變化
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentSearchQuery = s?.toString() ?: ""
                filterContacts(currentSearchQuery)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // 前往新增聯絡人畫面
        btnAdd.setOnClickListener {
            val intent = Intent(this, AddContactActivity::class.java)
            startForResult.launch(intent)
        }
    }

    /**
     * 即時過濾聯絡人清單（同時支援姓名、電話或 Email 比對）
     */
    private fun filterContacts(query: String) {
        filteredContacts.clear()
        if (query.isEmpty()) {
            filteredContacts.addAll(allContacts)
        } else {
            val lowerQuery = query.lowercase()
            for (contact in allContacts) {
                if (contact.name.lowercase().contains(lowerQuery) ||
                    contact.phone.lowercase().contains(lowerQuery) ||
                    contact.email.lowercase().contains(lowerQuery)
                ) {
                    filteredContacts.add(contact)
                }
            }
        }
        contactAdapter.notifyDataSetChanged()
    }

    /**
     * 自動生成 30 筆聯絡人假資料 (Mock Data)
     */
    private fun generateMockContacts(): List<Contact> {
        val names = listOf(
            "王小明", "李大華", "張美麗", "陳志明", "林雅婷",
            "黃文雄", "吳家豪", "劉怡君", "蔡宗翰", "楊淑芬",
            "許家瑋", "鄭雅文", "謝建宏", "郭佳穎", "洪冠宇",
            "曾郁婷", "廖偉翔", "賴詩涵", "邱品傑", "周心怡",
            "葉柏翰", "顏嘉玲", "莊智捷", "蕭佩君", "簡毓婷",
            "鐘育哲", "彭雅筑", "游承翰", "詹秀英", "羅哲瑋"
        )
        val mockData = ArrayList<Contact>()
        for (i in 1..30) {
            val name = names[(i - 1) % names.size]
            val phone = String.format("09%02d-%03d-%03d", i, (i * 37) % 1000, (i * 83) % 1000)
            val email = "contact$i@example.com"
            mockData.add(
                Contact(
                    id = i.toString(),
                    name = name,
                    phone = phone,
                    email = email
                )
            )
        }
        return mockData
    }
}
