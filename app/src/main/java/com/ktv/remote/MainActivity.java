package com.ktv.remote;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.CookieSyncManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

public class MainActivity extends Activity {

    private LinearLayout operatorLayout;
    private FrameLayout remoteContainer;
    private SwipeRefreshLayout swipeRefresh;
    private WebView webView;

    private static final String ALLOWED_DOMAIN = "megaswara.id";
    private static final String BASE_URL = "https://webapp.megaswara.id";
    private static final String DEFAULT_CODE = "313731";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);
        hideSystemUI();

        operatorLayout = findViewById(R.id.operatorLayout);
        remoteContainer = findViewById(R.id.remoteContainer);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        webView = findViewById(R.id.webView);

        Button btnScanConnect = findViewById(R.id.btnScanConnect);
        Button btnManualConnect = findViewById(R.id.btnManualConnect);
        Button btnCloseSession = findViewById(R.id.btnCloseSession);

        setupWebView();
        setupPullToRefresh();

        btnScanConnect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startQrScanner();
            }
        });

        btnManualConnect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showManualInputDialog();
            }
        });

        btnCloseSession.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmCloseSession();
            }
        });
    }

    private void setupPullToRefresh() {
        swipeRefresh.setColorSchemeColors(0xFF6200EE, 0xFFD32F2F);

        // Hanya aktifkan tarik refresh jika halaman sudah mentok paling atas
        swipeRefresh.setOnChildScrollUpCallback(new SwipeRefreshLayout.OnChildScrollUpCallback() {
            @Override
            public boolean canChildScrollUp(SwipeRefreshLayout parent, View child) {
                return webView.getScrollY() > 0;
            }
        });

        swipeRefresh.setOnRefreshListener(new SwipeRefreshLayout.OnRefreshListener() {
            @Override
            public void onRefresh() {
                if (webView.getUrl() != null && !"about:blank".equals(webView.getUrl())) {
                    webView.reload();
                } else {
                    swipeRefresh.setRefreshing(false);
                }
            }
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !isAllowedUrl(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    return !isAllowedUrl(request.getUrl().toString());
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                swipeRefresh.setRefreshing(false);
                if ("about:blank".equals(url)) {
                    view.clearHistory();
                }
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                swipeRefresh.setRefreshing(false);
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                if (error.getUrl() != null && isAllowedUrl(error.getUrl())) {
                    handler.proceed();
                } else {
                    handler.cancel();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient());
    }

    private boolean isAllowedUrl(String url) {
        if (url == null) return false;
        if ("about:blank".equals(url)) return true;
        try {
            Uri uri = Uri.parse(url.trim());
            String host = uri.getHost();
            return host != null && (host.equalsIgnoreCase(ALLOWED_DOMAIN)
                    || host.toLowerCase().endsWith("." + ALLOWED_DOMAIN));
        } catch (Exception e) {
            return false;
        }
    }

    private void startQrScanner() {
        IntentIntegrator integrator = new IntentIntegrator(this);
        integrator.setDesiredBarcodeFormats(IntentIntegrator.QR_CODE);
        integrator.setPrompt("Scan QR Code dari layar touchscreen KTV");
        integrator.setCameraId(0);
        integrator.setBeepEnabled(false);
        integrator.setOrientationLocked(false);
        integrator.initiateScan();
    }

    private void openRoomSession(String url) {
        operatorLayout.setVisibility(View.GONE);
        remoteContainer.setVisibility(View.VISIBLE);
        webView.loadUrl(url);
        hideSystemUI();
    }

    private void confirmCloseSession() {
        new AlertDialog.Builder(this)
                .setTitle("Tutup Sesi Room?")
                .setMessage("Koneksi ke room ini akan diputus dan cache dibersihkan agar siap dipakai di room lain.")
                .setPositiveButton("Ya, Close Sesi", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        closeSession();
                        hideSystemUI();
                    }
                })
                .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        hideSystemUI();
                    }
                })
                .show();
    }

    private void closeSession() {
        swipeRefresh.setRefreshing(false);
        webView.stopLoading();
        webView.loadUrl("about:blank");
        webView.clearHistory();
        webView.clearCache(true);
        webView.clearFormData();

        WebStorage.getInstance().deleteAllData();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
        } else {
            CookieSyncManager.createInstance(this);
            CookieManager.getInstance().removeAllCookie();
            CookieSyncManager.getInstance().sync();
        }

        remoteContainer.setVisibility(View.GONE);
        operatorLayout.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Sesi ditutup. Siap untuk room berikutnya.", Toast.LENGTH_SHORT).show();
    }

    private void showManualInputDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 24, 40, 12);

        final EditText inputIp = new EditText(this);
        inputIp.setHint("Masukkan IP Address");
        layout.addView(inputIp);

        final EditText inputMac = new EditText(this);
        inputMac.setHint("Masukkan MAC Address");
        layout.addView(inputMac);

        new AlertDialog.Builder(this)
                .setTitle("Input Manual Room")
                .setView(layout)
                .setPositiveButton("Hubungkan", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String ip = inputIp.getText().toString().trim();
                        String mac = inputMac.getText().toString().trim();

                        if (ip.isEmpty() || mac.isEmpty()) {
                            Toast.makeText(MainActivity.this, "IP dan MAC wajib diisi", Toast.LENGTH_SHORT).show();
                        } else {
                            String url = BASE_URL + "?mac=" + mac + "&ip=" + ip + "&code=" + DEFAULT_CODE;
                            openRoomSession(url);
                        }
                        hideSystemUI();
                    }
                })
                .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        hideSystemUI();
                    }
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null) {
            if (result.getContents() != null) {
                String scannedUrl = result.getContents().trim();
                if (isAllowedUrl(scannedUrl)) {
                    openRoomSession(scannedUrl);
                } else {
                    Toast.makeText(this, "QR ditolak! Bukan QR sistem KTV.", Toast.LENGTH_LONG).show();
                }
            }
            hideSystemUI();
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUI();
    }

    @Override
    public void onBackPressed() {
        if (remoteContainer.getVisibility() == View.VISIBLE && webView.canGoBack()) {
            int currentIndex = webView.copyBackForwardList().getCurrentIndex();
            if (currentIndex > 0) {
                String prevUrl = webView.copyBackForwardList().getItemAtIndex(currentIndex - 1).getUrl();
                if (!"about:blank".equals(prevUrl)) {
                    webView.goBack();
                }
            }
        }
    }
}
