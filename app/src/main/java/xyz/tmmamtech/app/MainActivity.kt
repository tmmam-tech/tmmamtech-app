package xyz.tmmamtech.app

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val handler = Handler(Looper.getMainLooper())

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = FrameLayout(this)

        // 1. إعداد WebView
        webView = WebView(this)
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        // 2. شريط التحميل العائم في أسفل الشاشة
        val downloadBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#E61A202C"))
            setPadding(40, 28, 40, 28)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                setMargins(24, 0, 24, 32)
            }
        }

        val downloadTitle = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
        }

        val downloadProgressText = TextView(this).apply {
            setTextColor(Color.parseColor("#A0AEC0"))
            textSize = 12f
            setPadding(0, 6, 0, 10)
        }

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        downloadBar.addView(downloadTitle)
        downloadBar.addView(downloadProgressText)
        downloadBar.addView(progressBar)

        // دعم التحميل مع تحديث شريط التقدم المباشر
        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            try {
                val request = DownloadManager.Request(Uri.parse(url))
                request.setMimeType(mimetype)
                val cookies = CookieManager.getInstance().getCookie(url)
                request.addRequestHeader("cookie", cookies)
                request.addRequestHeader("User-Agent", userAgent)
                request.setDescription("جارٍ تحميل الملف...")
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                request.setTitle(fileName)
                request.allowScanningByMediaScanner()
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val downloadId = dm.enqueue(request)

                downloadTitle.text = "جارٍ التحميل: $fileName"
                downloadProgressText.text = "0%"
                progressBar.progress = 0
                downloadBar.visibility = View.VISIBLE

                trackDownload(dm, downloadId, fileName, downloadTitle, downloadProgressText, progressBar, downloadBar)
            } catch (e: Exception) {
                Toast.makeText(applicationContext, "تعذّر بدء التحميل", Toast.LENGTH_SHORT).show()
            }
        }

        // واجهة الطباعة وحفظ PDF
        webView.addJavascriptInterface(WebAppInterface(this, webView), "AndroidPrinter")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url != null) {
                    view?.loadUrl(url)
                }
                return true
            }
        }

        webView.loadUrl("https://tmmamtech.xyz")
        rootLayout.addView(webView)
        rootLayout.addView(downloadBar)

        // 3. حاوية الفيديو الافتتاحي
        val videoContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val videoView = VideoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val videoUri = Uri.parse("android.resource://$packageName/${R.raw.intro}")
        videoView.setVideoURI(videoUri)

        videoView.setOnCompletionListener {
            videoContainer.animate()
                .alpha(0f)
                .setDuration(400)
                .withEndAction { videoContainer.visibility = View.GONE }
                .start()
        }

        videoView.setOnErrorListener { _, _, _ ->
            videoContainer.visibility = View.GONE
            true
        }

        videoContainer.setOnClickListener {
            videoView.stopPlayback()
            videoContainer.visibility = View.GONE
        }

        videoContainer.addView(videoView)
        rootLayout.addView(videoContainer)

        setContentView(rootLayout)
        videoView.start()
    }

    private fun trackDownload(
        dm: DownloadManager,
        downloadId: Long,
        fileName: String,
        titleView: TextView,
        progressTextView: TextView,
        progressBar: ProgressBar,
        container: LinearLayout
    ) {
        val runnable = object : Runnable {
            override fun run() {
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor = dm.query(query)
                if (cursor != null && cursor.moveToFirst()) {
                    val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1

                    val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    val downloaded = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx) else 0L
                    val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L

                    when (status) {
                        DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING -> {
                            if (total > 0) {
                                val percent = ((downloaded * 100L) / total).toInt()
                                val downloadedMb = downloaded / (1024.0 * 1024.0)
                                val totalMb = total / (1024.0 * 1024.0)
                                progressBar.isIndeterminate = false
                                progressBar.progress = percent
                                progressTextView.text = String.format(
                                    Locale.US,
                                    "%d%%  (%.2f MB / %.2f MB)",
                                    percent, downloadedMb, totalMb
                                )
                            } else {
                                progressBar.isIndeterminate = true
                                val downloadedMb = downloaded / (1024.0 * 1024.0)
                                progressTextView.text = String.format(Locale.US, "جارٍ التنزيل... %.2f MB", downloadedMb)
                            }
                            cursor.close()
                            handler.postDelayed(this, 500)
                        }
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            progressBar.isIndeterminate = false
                            progressBar.progress = 100
                            titleView.text = "اكتمل التحميل: $fileName"
                            progressTextView.text = "100% — تم الحفظ في مجلد التنزيلات (Downloads)"
                            cursor.close()
                            handler.postDelayed({ container.visibility = View.GONE }, 3000)
                        }
                        DownloadManager.STATUS_FAILED -> {
                            titleView.text = "فشل تحميل: $fileName"
                            progressTextView.text = "تحقق من اتصال الإنترنت وحاول مجدداً"
                            cursor.close()
                            handler.postDelayed({ container.visibility = View.GONE }, 3000)
                        }
                        else -> cursor.close()
                    }
                } else {
                    cursor?.close()
                }
            }
        }
        handler.post(runnable)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    class WebAppInterface(private val context: Context, private val webView: WebView) {
        @JavascriptInterface
        fun printPage() {
            webView.post {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("TmmamTech_Document")
                val builder = PrintAttributes.Builder()
                builder.setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                printManager.print("TmmamTech Document", printAdapter, builder.build())
            }
        }
    }
}
