package com.example.laba5ktpg

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class MainActivity : AppCompatActivity() {

    private lateinit var etFio: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPhone: TextInputEditText
    private lateinit var ivAvatar: ImageView
    private lateinit var btnLoadImage: Button
    private lateinit var btnSave: Button

    private lateinit var sharedPrefs: SharedPreferences
    private var currentAvatarPath: String = ""
    private var currentAvatarBitmap: Bitmap? = null

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val imageUri = result.data?.data
            if (imageUri != null) {
                val bitmap = getBitmapFromUri(imageUri)
                if (bitmap != null) {
                    currentAvatarBitmap = bitmap
                    ivAvatar.setImageBitmap(bitmap)
                    saveAvatarToInternalStorage(bitmap)
                } else {
                    Toast.makeText(this, "Не удалось загрузить изображение", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etFio = findViewById(R.id.etFio)
        etEmail = findViewById(R.id.etEmail)
        etPhone = findViewById(R.id.etPhone)
        ivAvatar = findViewById(R.id.ivAvatar)
        btnLoadImage = findViewById(R.id.btnLoadImage)
        btnSave = findViewById(R.id.btnSave)

        sharedPrefs = getSharedPreferences("user_data", Context.MODE_PRIVATE)

        btnLoadImage.setOnClickListener {
            openGallery()
        }

        btnSave.setOnClickListener {
            saveData()
        }

        loadSavedData()
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        galleryLauncher.launch(intent)
    }

    private fun getBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            val inputStream: InputStream? = contentResolver.openInputStream(uri)
            BitmapFactory.decodeStream(inputStream)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun saveAvatarToInternalStorage(bitmap: Bitmap) {
        val fileName = "avatar_${System.currentTimeMillis()}.jpg"
        val file = File(filesDir, fileName)
        try {
            FileOutputStream(file).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
                outputStream.flush()
            }
            currentAvatarPath = file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            currentAvatarPath = ""
        }
    }

    private fun loadAvatarFromInternalStorage(): Bitmap? {
        return if (currentAvatarPath.isNotEmpty()) {
            val file = File(currentAvatarPath)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else null
        } else null
    }

    private fun saveData() {
        val fio = etFio.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val phone = etPhone.text.toString().trim()

        val fioError = validateFio(fio)
        if (fioError != null) {
            Toast.makeText(this, fioError, Toast.LENGTH_SHORT).show()
            return
        }

        val emailError = validateEmail(email)
        if (emailError != null) {
            Toast.makeText(this, emailError, Toast.LENGTH_SHORT).show()
            return
        }

        val phoneError = validatePhone(phone)
        if (phoneError != null) {
            Toast.makeText(this, phoneError, Toast.LENGTH_SHORT).show()
            return
        }

        val normalizedPhone = normalizePhone(phone)

        with(sharedPrefs.edit()) {
            putString("fio", fio)
            putString("email", email)
            putString("phone", normalizedPhone)
            putString("avatar_path", currentAvatarPath)
            apply()
        }

        Toast.makeText(this, "Данные успешно сохранены", Toast.LENGTH_SHORT).show()
    }

    private fun loadSavedData() {
        val fio = sharedPrefs.getString("fio", "")
        val email = sharedPrefs.getString("email", "")
        val phone = sharedPrefs.getString("phone", "")
        currentAvatarPath = sharedPrefs.getString("avatar_path", "") ?: ""

        etFio.setText(fio)
        etEmail.setText(email)
        etPhone.setText(phone)

        val avatar = loadAvatarFromInternalStorage()
        if (avatar != null) {
            currentAvatarBitmap = avatar
            ivAvatar.setImageBitmap(avatar)
        } else {
            ivAvatar.setImageResource(R.drawable.ic_default_avatar)
        }
    }

    private fun validateFio(fio: String): String? {
        if (fio.isEmpty()) return "ФИО не может быть пустым"

        val words = fio.trim().split("\\s+".toRegex())
        if (words.size != 3) return "ФИО должно содержать ровно 3 слова"

        for (word in words) {
            if (word.any { it.isDigit() }) {
                return "ФИО не может содержать цифры"
            }
            if (word.isEmpty() || !word[0].isUpperCase()) {
                return "Каждое слово в ФИО должно начинаться с заглавной буквы"
            }
            if (word.drop(1).any { it.isUpperCase() }) {
                return "В ФИО все буквы после первой должны быть строчными"
            }
        }
        return null
    }

    private fun validateEmail(email: String): String? {
        if (email.isEmpty()) return "Email не может быть пустым"

        // Проверка на наличие @
        val atIndex = email.indexOf('@')
        if (atIndex == -1) return "Email должен содержать символ @"
        if (atIndex == 0) return "Локальная часть не может быть пустой"
        if (atIndex == email.length - 1) return "Домен не может быть пустым"

        val localPart = email.substring(0, atIndex)
        val domainPart = email.substring(atIndex + 1)

        if (localPart.isEmpty()) return "Локальная часть не может быть пустой"
        for (ch in localPart) {
            if (!ch.isLetterOrDigit() && ch != '.' && ch != '_' && ch != '-') {
                return "Локальная часть содержит недопустимые символы"
            }
        }
        if (localPart.startsWith('.') || localPart.endsWith('.')) {
            return "Локальная часть не может начинаться или заканчиваться точкой"
        }

        if (domainPart.isEmpty()) return "Домен не может быть пустым"

        val domainParts = domainPart.split('.')
        if (domainParts.size < 2) return "Домен должен содержать хотя бы одну точку"

        if (domainParts.size > 2) {
            return "Домен не может содержать больше одной точки"
        }

        for (part in domainParts) {
            if (part.isEmpty()) return "Домен не может содержать пустые части (две точки подряд)"
            for (ch in part) {
                if (!ch.isLetterOrDigit() && ch != '-') {
                    return "Домен содержит недопустимые символы"
                }
            }
            if (part.startsWith('-') || part.endsWith('-')) {
                return "Часть домена не может начинаться или заканчиваться дефисом"
            }
        }

        val tld = domainParts.last()
        if (tld.length < 2 || tld.length > 6) {
            return "Доменная зона должна быть длиной от 2 до 6 символов"
        }
        for (ch in tld) {
            if (!ch.isLetter()) {
                return "Доменная зона может содержать только буквы"
            }
        }

        return null
    }

    private fun validatePhone(phone: String): String? {
        if (phone.isEmpty()) return "Номер телефона не может быть пустым"

        for (ch in phone) {
            if (!ch.isDigit() && ch != '+' && ch != ' ' && ch != '-' && ch != '(' && ch != ')') {
                return "Номер содержит недопустимые символы: $ch"
            }
        }

        var openBracket = 0
        var closeBracket = 0
        var lastChar = ' '
        for (ch in phone) {
            if (ch == '(') {
                if (lastChar.isDigit()) return "Скобка '(' не может стоять после цифры"
                if (openBracket > closeBracket) return "Нельзя использовать вложенные скобки"
                openBracket++
            }
            if (ch == ')') {
                if (!lastChar.isDigit() && lastChar != ')') return "После ')' должна быть цифра или пробел"
                closeBracket++
            }
            lastChar = ch
        }
        if (openBracket != closeBracket) return "Непарные скобки в номере"
        if (openBracket > 1) return "Можно использовать только одни скобки"
        if (closeBracket > 1) return "Можно использовать только одни скобки"

        val cleaned = phone
            .replace(" ", "")
            .replace("-", "")
            .replace("(", "")
            .replace(")", "")

        if (!cleaned.startsWith("+7") && !cleaned.startsWith("8")) {
            return "Номер должен начинаться с +7 или 8"
        }

        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.length != 11) {
            return "Номер должен содержать 11 цифр"
        }

        return null
    }

    private fun normalizePhone(phone: String): String {
        var cleaned = phone.replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
        if (cleaned.startsWith("8")) {
            cleaned = "+7" + cleaned.substring(1)
        }
        if (!cleaned.startsWith("+")) {
            cleaned = "+$cleaned"
        }
        val digitsOnly = cleaned.filter { it.isDigit() }
        return "+${digitsOnly}"
    }
}