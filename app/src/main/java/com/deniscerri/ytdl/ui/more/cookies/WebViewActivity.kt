package com.deniscerri.ytdl.ui.more.cookies

import android.annotation.SuppressLint
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.webkit.CookieManagerCompat
import androidx.webkit.WebViewFeature
import com.deniscerri.ytdl.R
import com.deniscerri.ytdl.database.viewmodel.CookieViewModel
import com.deniscerri.ytdl.ui.BaseActivity
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttp


open class WebViewActivity : BaseActivity() {
    private lateinit var cookiesViewModel: CookieViewModel
    private var webView: WebView? = null
    private lateinit var toolbar: MaterialToolbar
    private lateinit var generateBtn: MaterialButton
    private lateinit var cookieManager: CookieManager
    private lateinit var url: String
    private lateinit var description: String

    @SuppressLint("SetJavaScriptEnabled")
    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.webview_activity)
        url = intent.getStringExtra("url") ?: return finish()
        description = intent.getStringExtra("description") ?: ""

        val incognito = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            this@WebViewActivity.packageName
        }.endsWith(":incognito_process")

        // AndroidX Startup only initializes the public suffix list in the main process.
        if (incognito) OkHttp.initialize(applicationContext)

        cookiesViewModel = ViewModelProvider(this)[CookieViewModel::class.java]
        val appbar = findViewById<AppBarLayout>(R.id.webview_appbarlayout)
        toolbar = appbar.findViewById(R.id.webviewToolbar)
        generateBtn = toolbar.findViewById(R.id.generate)

        toolbar.menu.findItem(R.id.get_data_sync_id)?.isVisible = false

        toolbar.setOnMenuItemClickListener { m : MenuItem ->
            when(m.itemId) {
                R.id.desktop -> {
                    m.isChecked = !m.isChecked
                    webView.apply {
                        if (this == null) {
                            m.isChecked = false
                            return@apply
                        }

                        configureDesktopMode(this, m.isChecked)
                        this.reload()
                    }
                }
                else -> {}
            }
            true
        }

        toolbar.setNavigationOnClickListener {
            finishAndRemoveTask()
        }

        val backCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView?.canGoBack() == true) {
                    webView?.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }

        onBackPressedDispatcher.addCallback(this@WebViewActivity, backCallback)

        generateBtn.setOnClickListener { generateCookies() }
        cookieManager = CookieManager.getInstance()

        webView = findViewById<WebView>(R.id.webview)
        webView?.apply {
            settings.run {
                javaScriptEnabled = true
                javaScriptCanOpenWindowsAutomatically = true

                domStorageEnabled = true
                if (!incognito) {
                    cacheMode = WebSettings.LOAD_DEFAULT
                    setGeolocationEnabled(true)
                } else {
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    setGeolocationEnabled(false)
                    if (savedInstanceState == null) WebStorage.getInstance().deleteAllData()

                    clearHistory()
                    clearCache(true)
                    clearFormData()
                }

                if (Build.VERSION.SDK_INT >= 26) {
                    safeBrowsingEnabled = true
                }
            }

            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            this.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    toolbar.title = view?.title.orEmpty()
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    if (request?.url?.scheme?.contains("http") == false) {
                        return true
                    }
                    return super.shouldOverrideUrlLoading(view, request)
                }
            }
            this.webChromeClient = object : WebChromeClient() {}
        }

        if (incognito && savedInstanceState == null) {
            generateBtn.isEnabled = false
            cookieManager.removeAllCookies {
                if (!isFinishing && !isDestroyed) {
                    generateBtn.isEnabled = true
                    webView?.loadUrl(url)
                }
            }
        } else {
            webView?.loadUrl(url)
        }
    }

    private fun generateCookies() {
        val currentUrl = webView?.url
        generateBtn.isEnabled = false
        generateBtn.setText(R.string.loading)
        lifecycleScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    val supportsInfo = WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)
                    val content = WebViewCookies.collect(url, currentUrl,
                        getInfo = { page ->
                            if (supportsInfo) {
                                runCatching { CookieManagerCompat.getCookieInfo(cookieManager, page) }
                                    .getOrDefault(emptyList())
                            } else emptyList()
                        },
                        getHeader = cookieManager::getCookie
                    ) ?: return@withContext false
                    cookiesViewModel.saveWebViewCookies(url, description, content)
                    true
                }
                if (saved) {
                    setResult(RESULT_OK)
                    finish()
                } else {
                    Toast.makeText(this@WebViewActivity, R.string.no_cookies_found, Toast.LENGTH_LONG).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(this@WebViewActivity, R.string.cookie_save_failed, Toast.LENGTH_LONG).show()
            } finally {
                generateBtn.setText(R.string.ok)
                generateBtn.isEnabled = true
            }
        }
    }

    private fun configureDesktopMode(webView: WebView, desktop: Boolean) {
        webView.settings.apply {
            if (desktop) {
                userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"
                useWideViewPort = true
                loadWithOverviewMode = true
            } else {
                userAgentString = WebSettings.getDefaultUserAgent(webView.context)
                useWideViewPort = false
                loadWithOverviewMode = false
            }
        }
    }
}
