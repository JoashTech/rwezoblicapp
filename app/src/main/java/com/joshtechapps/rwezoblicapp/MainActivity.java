package com.joshtechapps.rwezoblicapp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private ProgressBar progressBar;
    private SwipeRefreshLayout swipeRefreshLayout;
    private RelativeLayout errorLayout;
    private static final String URL = "https://rwezoblic.com";
    private boolean isNetworkAvailable = true;
    private float startY = 0; // Track touch start position

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize all views
        initializeViews();

        // Check internet and setup
        checkNetworkAndLoad();

        // Setup pull-to-refresh with scroll detection
        setupSwipeRefresh();

        // Setup WebView
        setupWebView();
    }

    private void initializeViews() {
        webView = findViewById(R.id.webView);
        progressBar = findViewById(R.id.progressBar);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        swipeRefreshLayout.setColorSchemeColors(
                getResources().getColor(R.color.colorPrimary),
                getResources().getColor(R.color.colorAccent),
                getResources().getColor(R.color.colorError)
        );
        errorLayout = findViewById(R.id.errorLayout);
    }

    private void checkNetworkAndLoad() {
        if (isNetworkAvailable()) {
            loadWebsite();
        } else {
            showErrorScreen("No Internet Connection",
                    "Please check your internet connection and try again.");
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        // Enable JavaScript
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setLoadWithOverviewMode(true);
        webView.getSettings().setUseWideViewPort(true);
        webView.getSettings().setBuiltInZoomControls(true);
        webView.getSettings().setDisplayZoomControls(false);
        webView.getSettings().setSupportZoom(true);
        webView.getSettings().setDefaultTextEncodingName("utf-8");
        webView.getSettings().setLoadsImagesAutomatically(true);

        // Set WebViewClient
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                progressBar.setVisibility(View.VISIBLE);
                errorLayout.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url.contains("rwezoblic.com")) {
                    return false;
                } else if (url.startsWith("tel:")) {
                    Intent intent = new Intent(Intent.ACTION_DIAL, android.net.Uri.parse(url));
                    startActivity(intent);
                    return true;
                } else if (url.startsWith("mailto:")) {
                    Intent intent = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse(url));
                    startActivity(intent);
                    return true;
                } else {
                    Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
                    startActivity(intent);
                    return true;
                }
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                if (!isNetworkAvailable()) {
                    showErrorScreen("No Internet Connection",
                            "Please check your internet connection and try again.");
                } else {
                    showErrorScreen("Page Load Error",
                            "We couldn't load the page. Please try again.");
                }
            }
        });

        // Set WebChromeClient for progress updates
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                    swipeRefreshLayout.setRefreshing(false);
                }
            }
        });

        // FIX: Prevent SwipeRefreshLayout from intercepting scroll gestures
        webView.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startY = event.getY();
                    // Allow SwipeRefreshLayout to intercept only if at top
                    swipeRefreshLayout.setEnabled(webView.getScrollY() == 0);
                    break;
                case MotionEvent.ACTION_MOVE:
                    float currentY = event.getY();
                    float deltaY = currentY - startY;
                    // If scrolling down (trying to scroll up within WebView)
                    // AND WebView is not at top, disable SwipeRefreshLayout
                    if (deltaY > 0 && webView.getScrollY() > 0) {
                        swipeRefreshLayout.setEnabled(false);
                    } else if (webView.getScrollY() == 0) {
                        // Only enable at top
                        swipeRefreshLayout.setEnabled(true);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    // Re-enable when touch ends
                    swipeRefreshLayout.setEnabled(webView.getScrollY() == 0);
                    break;
            }
            return false; // Let WebView handle the touch
        });
    }

    private void setupSwipeRefresh() {
        swipeRefreshLayout.setOnRefreshListener(() -> {
            if (isNetworkAvailable()) {
                webView.reload();
                errorLayout.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
            } else {
                swipeRefreshLayout.setRefreshing(false);
                showErrorScreen("No Internet Connection",
                        "Please check your internet connection and try again.");
                Toast.makeText(this, "No internet connection", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadWebsite() {
        webView.loadUrl(URL);
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
        isNetworkAvailable = activeNetworkInfo != null && activeNetworkInfo.isConnected();
        return isNetworkAvailable;
    }

    private void showErrorScreen(String title, String message) {
        webView.setVisibility(View.GONE);
        errorLayout.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.GONE);
        swipeRefreshLayout.setRefreshing(false);

        android.widget.TextView errorTitle = findViewById(R.id.errorTitle);
        android.widget.TextView errorMessage = findViewById(R.id.errorMessage);
        android.widget.Button retryButton = findViewById(R.id.retryButton);

        errorTitle.setText(title);
        errorMessage.setText(message);
        retryButton.setOnClickListener(v -> {
            if (isNetworkAvailable()) {
                errorLayout.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
                webView.reload();
            } else {
                Toast.makeText(this, "Still no internet connection", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_DOWN) {
            if (webView.canGoBack()) {
                webView.goBack();
                return true;
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("Exit Rwezoblic")
                        .setMessage("Are you sure you want to exit?")
                        .setPositiveButton("Yes", (dialog, which) -> finish())
                        .setNegativeButton("No", null)
                        .show();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    public void retryLoad(View view) {
        if (isNetworkAvailable()) {
            errorLayout.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.reload();
        } else {
            Toast.makeText(this, "No internet connection. Please check your network.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isNetworkAvailable() && webView.getVisibility() == View.VISIBLE) {
            showErrorScreen("No Internet Connection",
                    "Please check your internet connection and try again.");
        }
    }
}