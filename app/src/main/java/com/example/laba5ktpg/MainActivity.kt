package com.example.laba5ktpg// замени на свой пакет

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.android.material.textfield.TextInputEditText
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.regex.Pattern
import android.provider.OpenableColumns
import android.content.ContentResolver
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
        } catch (e: IOException) {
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
        val emailPattern = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
        )
        if (!emailPattern.matcher(email).matches()) {
            return "Введите корректный email"
        }
        return null
    }

    private fun validatePhone(phone: String): String? {
        if (phone.isEmpty()) return "Номер телефона не может быть пустым"
        val digitsOnly = phone.replace(Regex("[^\\d+]"), "")
        val regex = Regex("^(\\+7|8)\\d{10}$")
        if (!regex.matches(digitsOnly)) {
            return "Номер телефона должен быть российским (+7 или 8, затем 10 цифр)"
        }
        return null
    }

    private fun normalizePhone(phone: String): String {
        var digits = phone.replace(Regex("[^\\d+]"), "")
        if (digits.startsWith("8")) {
            digits = "+7${digits.substring(1)}"
        }
        if (!digits.startsWith("+")) {
            digits = "+$digits"
        }
        return digits
    }
}