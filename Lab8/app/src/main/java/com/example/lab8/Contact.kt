package com.example.lab8

/**
 * 聯絡人資料模型
 * @param id 聯絡人 ID
 * @param name 姓名
 * @param phone 電話
 * @param email 電子郵件
 */
data class Contact(
    val id: String,
    val name: String,
    val phone: String,
    val email: String
)
