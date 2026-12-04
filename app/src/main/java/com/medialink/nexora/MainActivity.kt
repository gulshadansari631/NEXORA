
package com.medialink.nexora

<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.GridLayout
import android.widget.ImageView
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
    private var selectedView = "All Media"
    private var hiddenFolderUri: Uri? = null

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            showGallery()
        }

    private val folderPicker =
    implementation("androidx.documentfile:documentfile:1.0.1")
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
                    Toast.makeText(this, "Folder permission not saved", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hiddenFolderUri = getPreferences(MODE_PRIVATE)
            .getString("hidden_folder_uri", null)?.let { Uri.parse(it) }

        buildScreen()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 20, 12, 12)
            setBackgroundColor(Color.rgb(247, 248, 252))
        }

        val heading = TextView(this).apply {
            text = "NEXORA"
            textSize = 28f
            setTextColor(Color.rgb(23, 37, 84))
            gravity = Gravity.CENTER
        }
        page.addView(heading)

        val subtitle = TextView(this).apply {
            text = "Your media, your permission"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
        }
        page.addView(subtitle)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        listOf("All Media", "Photos", "Videos", "Hidden Media", "MediaLink").forEach {
            label ->
            val button = Button(this).apply {
                text = label
                textSize = 9f
                setOnClickListener { onSection(label) }
            }
            nav.addView(button, LinearLayout.LayoutParams(0, -2, 1f))
        }
        page.addView(nav)

        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(page)
        onSection("All Media")
    }

    private fun onSection(section: String) {
        selectedView = section
        content.removeAllViews()

        when (section) {
            "All Media", "Photos", "Videos" -> {
                addMessage("Your accessible gallery")
                addButton("Allow / Refresh Gallery") { requestMediaAccess() }
                showGallery()
            }

            "Hidden Media" -> {
                addMessage("Choose a folder you own.")
                addButton("Choose Folder") { folderPicker.launch(null) }
                showHiddenFolder()
            }

            "MediaLink" -> {
                addMessage("MediaLink pairing is not connected yet.")
                addMessage("No media is uploaded or shared.")
            }
        }
    }

    private fun requestMediaAccess() {
        val permissions = when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= 33 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        mediaPermissionLauncher.launch(permissions)
    }

    private fun hasImageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= 34) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) ==
                PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasVideoAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= 34) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) ==
                PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun showGallery() {
        if (!::content.isInitialized ||
            selectedView !in listOf("All Media", "Photos", "Videos")) return

        content.removeAllViews()

        if (selectedView != "Videos" && hasImageAccess()) {
            addMessage("PHOTOS")
            showThumbnails(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false)
        }

        if (selectedView != "Photos" && hasVideoAccess()) {
            addMessage("VIDEOS")
            showThumbnails(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
        }

        if (!hasImageAccess() && !hasVideoAccess()) {
            addMessage("Allow media permission to view your gallery.")
        }
    }

    private fun showThumbnails(collection: Uri, isVideo: Boolean) {
        val projection = if (isVideo) {
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.Video.Media.DURATION)
        } else {
            arrayOf(MediaStore.MediaColumns._ID)
        }

        val grid = GridLayout(this).apply {
            columnCount = 3
            useDefaultMargins = true
        }

        try {
            contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val durationColumn = if (isVideo) {
                    cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val itemUri = Uri.withAppendedPath(collection, id.toString())

                    val cell = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                    }

                    val image = ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setBackgroundColor(Color.LTGRAY)
                    }

                    val size = (resources.displayMetrics.widthPixels / 3) - 24
                    cell.addView(image, LinearLayout.LayoutParams(size, size))

                    try {
                        if (Build.VERSION.SDK_INT >= 29) {
                            image.setImageBitmap(
                                contentResolver.loadThumbnail(
                                    itemUri,
                                    android.util.Size(size, size),
                                    null
                                )
                            )
                        } else {
                            image.setImageURI(itemUri)
                        }
                    } catch (_: Exception) {
                        image.setImageResource(android.R.drawable.ic_menu_gallery)
                    }

                    if (isVideo && durationColumn >= 0) {
                        val duration = cursor.getLong(durationColumn)
                        val seconds = duration / 1000
                        val time = TextView(this).apply {
                            text = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
                            textSize = 12f
                            setTextColor(Color.DKGRAY)
                        }
                        cell.addView(time)
                    }

                    cell.setOnClickListener {
                        openMedia(itemUri, isVideo)
                    }

                    grid.addView(cell)
                }
            }
        } catch (_: SecurityException) {
            addMessage("Some media is not accessible.")
        }

        content.addView(grid)
    }

    private fun openMedia(uri: Uri, isVideo: Boolean) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, if (isVideo) "video/*" else "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "No app available to open this media.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showHiddenFolder() {
        if (!::content.isInitialized || selectedView != "Hidden Media") return

        val uri = hiddenFolderUri
        if (uri == null) {
            addMessage("No folder selected.")
            return
        }

        val folder = DocumentFile.fromTreeUri(this, uri)
        if (folder == null || !folder.canRead()) {
            addMessage("Choose the folder again.")
            return
        }

        val files = folder.listFiles().filter {
            it.isFile &&
                (it.type?.startsWith("image/") == true ||
                 it.type?.startsWith("video/") == true)
        }

        addMessage("Folder: ${folder.name ?: "Selected folder"}")
        addMessage("Media files found: ${files.size}")
        addMessage("Only files directly inside this folder are counted.")
    }

    private fun addMessage(value: String) {
        val text = TextView(this).apply {
            this.text = value
            textSize = 16f
            setTextColor(Color.DKGRAY)
            setPadding(8, 12, 8, 12)
        }
        content.addView(text)
    }

    private fun addButton(label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            setOnClickListener { action() }
        }
        content.addView(button)
    }
}
