package id.ziyara.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import id.ziyara.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var lastBackPressedMs: Long = 0L
    private var isUpdatingNavProgrammatically = false
    private var lastRequestedUrl: String = URL_HOME
    private var hasMainFrameError = false

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback ?: return@registerForActivityResult
            val uris = if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            } else {
                null
            }
            callback.onReceiveValue(uris)
            filePathCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupWebView()
        setupBottomNavigation()
        setupSwipeRefresh()
        setupOfflineRetry()
        setupBackHandler()

        if (savedInstanceState != null) {
            binding.webView.restoreState(savedInstanceState)
        } else {
            val startUrl = intent?.getStringExtra(EXTRA_START_URL)?.takeIf { isAllowedInternalUrl(it) }
                ?: URL_HOME
            loadPage(startUrl)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val startUrl = intent.getStringExtra(EXTRA_START_URL)?.takeIf { isAllowedInternalUrl(it) }
        if (startUrl != null) {
            loadPage(startUrl)
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right,
                bottom = systemBars.bottom
            )
            insets
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(binding.webView, true)

        with(binding.webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        binding.webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val url = uri.toString()

                // Keep ziyara.id HTTPS pages inside the app
                if (isAllowedInternalUrl(url)) {
                    return false
                }

                // Route WhatsApp, phone, email, SMS, maps, and external links outside WebView
                openExternalUri(uri)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                hasMainFrameError = false
                if (!url.isNullOrBlank()) {
                    lastRequestedUrl = url
                    syncBottomNavWithUrl(url)
                }
                binding.progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                binding.swipeRefresh.isRefreshing = false
                binding.progressBar.visibility = View.GONE
                if (!hasMainFrameError) {
                    showWebView()
                }
                if (!url.isNullOrBlank()) {
                    syncBottomNavWithUrl(url)
                }
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    hasMainFrameError = true
                    binding.swipeRefresh.isRefreshing = false
                    binding.progressBar.visibility = View.GONE
                    showOfflineState()
                }
            }
        }

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                binding.progressBar.progress = newProgress
                if (newProgress >= 100) {
                    binding.progressBar.visibility = View.GONE
                } else {
                    binding.progressBar.visibility = View.VISIBLE
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val chooserIntent = fileChooserParams?.createIntent() ?: return false
                return try {
                    fileChooserLauncher.launch(chooserIntent)
                    true
                } catch (_: ActivityNotFoundException) {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = null
                    Toast.makeText(
                        this@MainActivity,
                        "Tidak ada aplikasi pemilih file",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            if (isUpdatingNavProgrammatically) {
                return@setOnItemSelectedListener true
            }
            val targetUrl = when (item.itemId) {
                R.id.nav_home -> URL_HOME
                R.id.nav_agency -> URL_AGENCY
                R.id.nav_admin -> URL_ADMIN
                else -> return@setOnItemSelectedListener false
            }
            loadPage(targetUrl)
            true
        }

        // Reselecting active tab refreshes the current section
        binding.bottomNav.setOnItemReselectedListener { item ->
            val targetUrl = when (item.itemId) {
                R.id.nav_home -> URL_HOME
                R.id.nav_agency -> URL_AGENCY
                R.id.nav_admin -> URL_ADMIN
                else -> return@setOnItemReselectedListener
            }
            if (isNetworkAvailable()) {
                binding.webView.loadUrl(targetUrl)
            } else {
                showOfflineState()
            }
        }
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(R.color.gold_primary, R.color.gold_dark)
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ ->
            binding.webView.scrollY > 0
        }
        binding.swipeRefresh.setOnRefreshListener {
            if (isNetworkAvailable()) {
                binding.webView.reload()
            } else {
                binding.swipeRefresh.isRefreshing = false
                showOfflineState()
            }
        }
    }

    private fun setupOfflineRetry() {
        binding.btnRetry.setOnClickListener {
            loadPage(lastRequestedUrl)
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.webView.canGoBack()) {
                    binding.webView.goBack()
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressedMs < 2000L) {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    } else {
                        lastBackPressedMs = now
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.press_back_again),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        })
    }

    private fun loadPage(url: String) {
        lastRequestedUrl = url
        syncBottomNavWithUrl(url)
        if (!isNetworkAvailable()) {
            showOfflineState()
            return
        }
        showWebView()
        binding.webView.loadUrl(url)
    }

    private fun syncBottomNavWithUrl(url: String) {
        val path = Uri.parse(url).path.orEmpty().lowercase()
        val desiredId = when {
            path.startsWith("/admin") -> R.id.nav_admin
            path.startsWith("/keagenan") -> R.id.nav_agency
            else -> R.id.nav_home
        }
        if (binding.bottomNav.selectedItemId != desiredId) {
            isUpdatingNavProgrammatically = true
            binding.bottomNav.selectedItemId = desiredId
            isUpdatingNavProgrammatically = false
        }
    }

    private fun isAllowedInternalUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return host == ALLOWED_HOST_ROOT || host.endsWith(".$ALLOWED_HOST_ROOT")
    }

    private fun openExternalUri(uri: Uri) {
        val intent = if (uri.scheme?.equals("intent", ignoreCase = true) == true) {
            try {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            } catch (_: Exception) {
                null
            }
        } else {
            Intent(Intent.ACTION_VIEW, uri)
        }

        if (intent == null) return

        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val fallbackUrl = intent.getStringExtra("browser_fallback_url")
            if (!fallbackUrl.isNullOrBlank()) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, "Tidak ada aplikasi untuk membuka tautan", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Tidak ada aplikasi untuk membuka tautan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun showOfflineState() {
        binding.offlineContainer.visibility = View.VISIBLE
        binding.swipeRefresh.visibility = View.GONE
    }

    private fun showWebView() {
        binding.offlineContainer.visibility = View.GONE
        binding.swipeRefresh.visibility = View.VISIBLE
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.webView.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        binding.webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val ALLOWED_HOST_ROOT = "ziyara.id"
        private const val EXTRA_START_URL = "start_url"
        private const val URL_HOME = "https://www.ziyara.id/"
        private const val URL_AGENCY = "https://www.ziyara.id/keagenan"
        private const val URL_ADMIN = "https://www.ziyara.id/admin"
    }
}
