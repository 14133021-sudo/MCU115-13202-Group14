package com.example.lab8

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * 新增聯絡人頁面
 */
class AddContactActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_add_contact)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val edName = findViewById<EditText>(R.id.edName)
        val edPhone = findViewById<EditText>(R.id.edPhone)
        val edEmail = findViewById<EditText>(R.id.edEmail)
        val btnConfirm = findViewById<Button>(R.id.btnConfirm)

        btnConfirm.setOnClickListener {
            val name = edName.text.toString().trim()
            val phone = edPhone.text.toString().trim()
            val email = edEmail.text.toString().trim()

            when {
                name.isEmpty() -> Toast.makeText(this, "請輸入姓名", Toast.LENGTH_SHORT).show()
                phone.isEmpty() -> Toast.makeText(this, "請輸入電話", Toast.LENGTH_SHORT).show()
                email.isEmpty() -> Toast.makeText(this, "請輸入 Email", Toast.LENGTH_SHORT).show()
                else -> {
                    val intent = Intent().apply {
                        putExtra("name", name)
                        putExtra("phone", phone)
                        putExtra("email", email)
                    }
                    setResult(Activity.RESULT_OK, intent)
                    finish()
                }
            }
        }
    }
}
