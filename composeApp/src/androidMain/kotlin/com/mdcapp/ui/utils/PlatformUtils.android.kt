package com.mdcapp.ui.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mdcapp.OrdersApp
import com.mdcapp.domain.config.downloadInstaller
import com.mdcapp.domain.logic.SharedDocument
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.get

@Composable
actual fun AppBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled, onBack)
}

@Composable
actual fun getScreenWidthDp(): Dp {
    return LocalConfiguration.current.screenWidthDp.dp
}

@Composable
actual fun rememberFilePickerLauncher(onFilePicked: (SharedDocument) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            println("FilePicker: URI seleccionada: $uri")
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val mimeType =
                        context.contentResolver.getType(uri) ?: "application/octet-stream"
                    println("FilePicker: MimeType resuelto: $mimeType")
                    var fileName = "comprobante"
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1 && cursor.moveToFirst()) {
                            fileName = cursor.getString(nameIndex) ?: "comprobante"
                            println("FilePicker: Nombre del archivo: $fileName")
                        }
                    }
                    println("FilePicker: Leyendo bytes del archivo...")
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        println("FilePicker: Lectura exitosa. Tamaño: ${bytes.size} bytes")
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            onFilePicked(SharedDocument(bytes, mimeType, fileName))
                        }
                    } else {
                        println("FilePicker ERROR: Los bytes leídos son nulos o vacíos.")
                    }
                } catch (e: Exception) {
                    println("FilePicker ERROR: Excepción al leer el archivo - ${e.message}")
                    e.printStackTrace()
                }
            }
        } else {
            println("FilePicker ERROR: La URI seleccionada es null (cancelado o error)")
        }
    }
    return {
        launcher.launch(arrayOf("image/*", "application/pdf"))
    }
}

actual fun showToast(message: String) {
    try {
        val context = OrdersApp.getCurrentActivity() ?: get<Context>(Context::class.java)
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        // ignore
    }
}

actual fun closeApp() {
    val activity = OrdersApp.getCurrentActivity()
    if (activity != null) {
        activity.finishAffinity()
    } else {
        kotlin.system.exitProcess(0)
    }
}

actual fun shareText(text: String, title: String) {
    try {
        val context = get<Context>(Context::class.java)
        val sendIntent: Intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val shareIntent = Intent.createChooser(sendIntent, title)
        shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(shareIntent)
    } catch (e: Exception) {
        // Log error
    }
}

class AndroidAppInstaller(private val context: Context) : AppInstaller {
    override fun downloadAndInstall(url: String, version: String) {
        downloadInstaller(context, url, version)
    }
}

actual fun getAppInstaller(context: Any?): AppInstaller {
    val ctx = context as? Context ?: get(Context::class.java)
    return AndroidAppInstaller(ctx)
}

actual val isAndroid: Boolean = true
