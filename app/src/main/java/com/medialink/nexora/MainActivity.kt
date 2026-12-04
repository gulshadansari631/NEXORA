
package com.medialink.nexora

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.content.pm.PackageManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var resultText: TextView

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            checkAndShowImages()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }

        val title = TextView(this).apply {
            text = "Welcome to NEXORA"
            textSize = 26f
        }

        val button = Button(this).apply {
            text = "Select Photo Access"
            setOnClickListener { requestPhotoPermission() }
        }

        resultText = TextView(this).apply {
            text = "Tap the button to check your accessible photos."
            textSize = 16f
        }

        layout.addView(title)
        layout.addView(button)
        layout.addView(resultText)

        setContentView(layout)
    }

    private fun requestPhotoPermission() {
        val permissions = if (Build.VERSION.SDK_INT >= 34) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
        } else if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        permissionLauncher.launch(permissions)
    }

    private fun checkAndShowImages() {
        val permission = when {
            Build.VERSION.SDK_INT >= 34 ->
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                ) == PackageManager.PERMISSION_GRANTED

            Build.VERSION.SDK_INT >= 33 ->
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED

            else ->
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
        }

        if (permission) {
            val cursor = contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                null,
                null,
                null
            )

            val count = cursor?.count ?: 0
            cursor?.close()

            resultText.text = "Accessible photos: $count"
        } else {
            resultText.text = "Photo permission was not granted."

            Toast.makeText(
                this,
                "Please allow photo access to continue.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
