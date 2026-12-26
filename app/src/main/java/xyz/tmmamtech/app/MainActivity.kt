package xyz.tmmamtech.app

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        // تفعيل التسريع العتادي لمعالجة الرسوميات والتقليب بسلاسة ومنع التقطيع
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false

            // تحسين سرعة التحميل والتقليب وتقليل استهلاك البيانات عبر الكاش
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        // ربط واجهة JavaScript للطباعة وحفظ PDF من صفحة exam-builder.html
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
    }

    // زر الرجوع في الهاتف يرجع للصفحة السابقة داخل الموقع بدلاً من إغلاق التطبيق
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    // كلاس الطباعة وحفظ الصفحة كـ PDF بمقاس A4
    class WebAppInterface(private val context: Context, private val webView: WebView) {
        @JavascriptInterface
        fun printPage() {
            webView.post {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("TmmamTech_Document")
                val jobName = "TmmamTech Document"
                val builder = PrintAttributes.Builder()
                builder.setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                printManager.print(jobName, printAdapter, builder.build())
            }
        }
    }
}
