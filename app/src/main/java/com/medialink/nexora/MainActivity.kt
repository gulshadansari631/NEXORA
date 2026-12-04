
package com.medialink.nexora

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile

class MainActivity : ComponentActivity() {
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private var selectedView = "All Media"
    private var hiddenFolderUri: Uri? = null

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            showMediaSummary()
        }

    private val folderPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                try {
                    contentResolver.takePersistableUriPermission(uri, flags)
                    getPreferences(MODE_PRIVATE).edit()
                        .putString("hidden_folder_uri", uri.toString()).apply()
                    hiddenFolderUri = uri
                    showHiddenFolder()
                } catch (_: SecurityException) {
                    Toast.makeText(this, "Folder permission was not saved.", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = getPreferences(MODE_PRIVATE).getString("hidden_folder_uri", null)
        hiddenFolderUri = saved?.let { Uri.parse(it) }
        buildScreen()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
            setBackgroundColor(0xFFF7F8FC.toInt())
        }

        val heading = TextView(this).apply {
            text = "NEXORA"
            textSize = 28f
            setTextColor(0xFF172554.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        page.addView(heading)

        val subtitle = TextView(this).apply {
            text = "Your media, your permission"
            textSize = 14f
            setTextColor(0xFF64748B.toInt())
        }
        page.addView(subtitle)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        listOf("All Media", "Photos", "Videos", "Hidden Media", "MediaLink").forEach { label ->
            val button = Button(this).apply {
                text = label
                textSize = 10f
                setOnClickListener { onSection(label) }
            }
            nav.addView(button, LinearLayout.LayoutParams(0, -2, 1f))
        }
        page.addView(nav)

        status = TextView(this).apply {
            text = "Choose a section. NEXORA only reads media you authorize."
            textSize = 15f
            setTextColor(0xFF1E293B.toInt())
            setPadding(0, 24, 0, 12)
        }
        page.addView(status)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scroll = ScrollView(this).apply {
            addView(content)
        }
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(page)
        onSection("All Media")
    }

    private fun onSection(section: String) {
        selectedView = section
        content.removeAllViews()

        when (section) {
            "All Media", "Photos", "Videos" -> {
                addMessage("Media access is requested only when you tap the button below.")
                addAction("Allow and scan media") {
                    requestMediaAccess()
                }
                showMediaSummary()
            }

            "Hidden Media" -> {
                addMessage("Choose a folder you own and want NEXORA to display. This does not unlock protected app vaults.")
                addAction("Choose folder") {
                    folderPicker.launch(null)
                }
                showHiddenFolder()
            }

            "MediaLink" -> {
                addMessage("MediaLink pairing is not connected yet. A secure backend and website integration must be deployed first.")
                addMessage("No media is uploaded or shared from this screen.")
                addAction("Pairing setup information") {
                    Toast.makeText(
                        this,
                        "Pairing is a placeholder in this build.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun requestMediaAccess() {
        val permissions = if (Build.VERSION.SDK_INT >= 34) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
        } else if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        mediaPermissionLauncher.launch(permissions)
    }

    private fun hasImageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= 34) {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                ) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasVideoAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= 34) {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                ) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun showMediaSummary() {
        if (!::content.isInitialized ||
            selectedView !in listOf("All Media", "Photos", "Videos")
        ) return

        content.removeAllViews()

        val imageCount = if (hasImageAccess()) {
            countMedia(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        } else null

        val videoCount = if (hasVideoAccess()) {
            countMedia(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        } else null

        val message = when (selectedView) {
            "Photos" -> "Photos available: ${imageCount ?: "permission not granted"}"
            "Videos" -> "Videos available: ${videoCount ?: "permission not granted"}"
            else -> "Photos available: ${imageCount ?: "permission not granted"}\nVideos available: ${videoCount ?: "permission not granted"}"
        }

        addMessage(message)

        if (imageCount == null || videoCount == null) {
            addMessage("Android may limit access to selected media only.")
        }
    }

    private fun countMedia(uri: Uri): Int {
        var count = 0

        try {
            contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID),
                null,
                null,
                null
            )?.use {
                count = it.count
            }
        } catch (_: SecurityException) {
            return 0
        }

        return count
    }

    private fun showHiddenFolder() {
        if (!::content.isInitialized || selectedView != "Hidden Media") return

        val uri = hiddenFolderUri

        if (uri == null) {
            addMessage("No folder selected yet.")
            return
        }

        val folder = DocumentFile.fromTreeUri(this, uri)

        if (folder == null || !folder.canRead()) {
            addMessage("This folder is no longer available. Choose it again.")
            return
        }

        val files = folder.listFiles().filter {
            it.isFile &&
                (it.type?.startsWith("image/") == true ||
                 it.type?.startsWith("video/") == true)
        }

        addMessage("Selected folder: ${folder.name ?: "User-selected folder"}")
        addMessage("Supported media files found: ${files.size}")
        addMessage("Only files directly inside this selected folder are counted.")
    }

    private fun addMessage(value: String) {
        val text = TextView(this).apply {
            this.text = value
            textSize = 15f
            setTextColor(0xFF334155.toInt())
            setPadding(0, 10, 0, 10)
        }

        content.addView(text)
    }

    private fun addAction(label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            setOnClickListener { action() }
        }

        content.addView(button)
    }
}
