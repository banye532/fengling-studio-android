package com.fengling.studio;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final String HOME = "https://fengling-studio.surge.sh/";
    private static final String NOVEL_URL = "https://fengling-novel.surge.sh/";
    private static final String[] TAB_LABELS = {"首页", "介绍", "团队", "业务", "历程", "联系", "小说"};
    private static final String[] TAB_HREFS = {"#home", "#about", "#team", "#business", "#history", "#contact", NOVEL_URL};
    private static final int NOVEL_TAB = 6;

    private static final int LIGHT_BG = 0xFFEEF3FB;
    private static final int DARK_BG = 0xFF020410;
    private static final int LIGHT_ACCENT = 0xFF0077CC;
    private static final int DARK_ACCENT = 0xFF00CCFF;

    private FrameLayout root;
    private WebView webView;
    private ProgressBar progress;
    private LinearLayout tabRow;
    private View tabDivider;
    private View[] tabIndicators;
    private TextView[] tabTexts;
    private FrameLayout splash;
    private boolean isLight = false;
    private int selectedTab = 0;
    private TextView pullHint;
    private float touchDownY;
    private boolean pulling;
    private int pullThreshold;
    private long updateDownloadId = -1;
    private String pendingUpdateApk;
    private String pendingUpdateVersion;
    private boolean waitingInstallPermission = false;
    private BroadcastReceiver updateReceiver;
    private boolean installPromptVisible = false;
    private boolean showingNovel = false;
    private int pendingTabIndex = -1;
    private static final java.util.HashMap<String, String> B23_MIDS = new java.util.HashMap<>();
    static {
        B23_MIDS.put("bNMyWiQ", "3493298536713131");
        B23_MIDS.put("nc8xMNe", "3691002567067977");
        B23_MIDS.put("fi05x3E", "3493116745091881");
        B23_MIDS.put("d6WuOvG", "3546730708601610");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isLight = false;

        root = new FrameLayout(this);
        root.setBackgroundColor(DARK_BG);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout webHolder = new FrameLayout(this);
        column.addView(webHolder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        webView = new WebView(this);
        webView.setBackgroundColor(DARK_BG);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                return true;
            }
        });
        webHolder.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        plp.gravity = Gravity.TOP;
        progress.setLayoutParams(plp);
        progress.setVisibility(View.GONE);
        webHolder.addView(progress);

        pullThreshold = dp(90);
        pullHint = new TextView(this);
        pullHint.setText("下拉刷新");
        pullHint.setTextSize(11);
        pullHint.setTextColor(Color.WHITE);
        pullHint.setPadding(dp(14), dp(6), dp(14), dp(6));
        android.graphics.drawable.GradientDrawable pg = new android.graphics.drawable.GradientDrawable();
        pg.setColor(0xCC0A0F1E);
        pg.setCornerRadius(dp(999));
        pullHint.setBackground(pg);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = dp(10);
        pullHint.setLayoutParams(hlp);
        pullHint.setVisibility(View.GONE);
        webHolder.addView(pullHint);

        tabDivider = new View(this);
        tabDivider.setBackgroundColor(0xFF1A2338);
        column.addView(tabDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setBackgroundColor(0xFF0A0F1E);
        tabRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        column.addView(tabRow);

        tabIndicators = new View[TAB_LABELS.length];
        tabTexts = new TextView[TAB_LABELS.length];
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int index = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setClickable(true);
            item.setFocusable(true);

            View indicator = new View(this);
            item.addView(indicator, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

            TextView text = new TextView(this);
            text.setText(TAB_LABELS[i]);
            text.setTextSize(12);
            text.setGravity(Gravity.CENTER);
            text.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            item.addView(text);

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    selectTab(index, true);
                }
            });

            tabRow.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            tabIndicators[i] = indicator;
            tabTexts[i] = text;
        }

        root.addView(column);

        // 启动画面
        splash = new FrameLayout(this);
        splash.setBackgroundColor(DARK_BG);
        splash.setClickable(true);
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        center.setLayoutParams(clp);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        center.addView(icon, new LinearLayout.LayoutParams(dp(88), dp(88)));

        TextView title = new TextView(this);
        title.setText("风铃工作室");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(18);
        center.addView(title, tlp);

        ProgressBar splashBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        splashBar.setIndeterminate(true);
        splashBar.setMax(100);
        splashBar.setContentDescription("正在加载");
        splashBar.setProgressTintList(android.content.res.ColorStateList.valueOf(DARK_ACCENT));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(96), dp(3));
        blp.topMargin = dp(20);
        center.addView(splashBar, blp);

        splash.addView(center);
        root.addView(splash);

        setContentView(root);
        applyTheme(false);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString(s.getUserAgentString() + " FenglingStudioApp/1.1.0");
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }

        webView.addJavascriptInterface(new Bridge(), "Android");

        webView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        touchDownY = event.getY();
                        pulling = false;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (!pulling) {
                            if (event.getY() - touchDownY > dp(12)
                                    && !webView.canScrollVertically(-1)) {
                                pulling = true;
                            } else {
                                break;
                            }
                        }
                        {
                            float dy = Math.max(0f, event.getY() - touchDownY);
                            float p = Math.min(1f, dy / (pullThreshold * 1.6f));
                            pullHint.setVisibility(View.VISIBLE);
                            pullHint.setAlpha(Math.min(1f, p * 1.3f));
                            pullHint.setTranslationY(Math.min(dy, dp(90)) * 0.45f);
                            pullHint.setText(dy > pullThreshold ? "松开刷新" : "下拉刷新");
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (pulling) {
                            float dy = Math.max(0f, event.getY() - touchDownY);
                            if (dy > pullThreshold) {
                                pullHint.setText("刷新中…");
                                pullHint.setTranslationY(0f);
                                webView.reload();
                            } else {
                                hidePullHint();
                            }
                        }
                        pulling = false;
                        break;
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                progress.setProgress(newProgress);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme != null && (scheme.equals("http") || scheme.equals("https"))) {
                    String host = uri.getHost();
                    if (host != null && host.endsWith("surge.sh")) {
                        return false;
                    }
                    if (isBilibiliHost(host)) {
                        handleBilibili(uri);
                        return true;
                    }
                    openInBrowser(uri.toString());
                    return true;
                }
                return false;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    hidePullHint();
                    hideSplash();
                    showOffline();
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
                if (isNovelUrl(url)) {
                    showingNovel = true;
                    pendingTabIndex = -1;
                    selectedTab = NOVEL_TAB;
                    selectTab(selectedTab, false);
                } else if (isOfficialUrl(url)) {
                    boolean fromNovel = showingNovel;
                    showingNovel = false;
                    injectAppCss();
                    injectAppHistory();
                    if (pendingTabIndex >= 0) {
                        int idx = pendingTabIndex;
                        pendingTabIndex = -1;
                        selectedTab = idx;
                        selectTab(idx, false);
                        final String href = TAB_HREFS[idx];
                        final String js = "(function(){var a=document.querySelector('.menu-link[href=\"" + href
                                + "\"]');if(a)a.click();window.scrollTo(0,0);})()";
                        webView.evaluateJavascript(js, null);
                    } else if (fromNovel) {
                        selectedTab = 0;
                        selectTab(0, false);
                    }
                }
                hidePullHint();
                hideSplash();
            }
        });

        registerUpdateReceiver();
        checkPendingUpdateDownload();
        webView.loadUrl(HOME);
        checkForUpdate(false);
    }


    private boolean isNovelUrl(String url) {
        if (url == null) return false;
        String host = Uri.parse(url).getHost();
        return "fengling-novel.surge.sh".equals(host);
    }

    private boolean isOfficialUrl(String url) {
        if (url == null) return false;
        String host = Uri.parse(url).getHost();
        return "fengling-studio.surge.sh".equals(host)
                || "fengling-workshop.surge.sh".equals(host)
                || "fengling-preview.surge.sh".equals(host);
    }

    private boolean isBilibiliHost(String host) {
        if (host == null) return false;
        return host.endsWith("bilibili.com") || host.endsWith("b23.tv")
                || host.endsWith("bili2233.cn") || host.endsWith("bili.tv");
    }

    private void handleBilibili(final Uri uri) {
        final String host = uri.getHost() == null ? "" : uri.getHost();
        final String path = uri.getPath() == null ? "" : uri.getPath();
        if (host.endsWith("b23.tv") || host.endsWith("bili2233.cn")) {
            final String code = path.replace("/", "");
            if (B23_MIDS.containsKey(code)) {
                openBilibili(B23_MIDS.get(code), uri.toString());
                return;
            }
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String finalUrl = resolveFinalUrl(uri.toString());
                    final String mid = extractMid(finalUrl != null ? finalUrl : "");
                    final String webUrl = finalUrl != null ? finalUrl : uri.toString();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            openBilibili(mid, webUrl);
                        }
                    });
                }
            }).start();
            return;
        }
        openBilibili(extractMid(uri.toString()), uri.toString());
    }

    private String resolveFinalUrl(String url) {
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL u = new java.net.URL(url);
            conn = (java.net.HttpURLConnection) u.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36");
            conn.connect();
            conn.getResponseCode();
            java.net.URL finalUrl = conn.getURL();
            return finalUrl != null ? finalUrl.toString() : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Exception ignored) { }
            }
        }
    }

    private String extractMid(String url) {
        if (url == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/space/(\\d+)").matcher(url);
        if (m.find()) return m.group(1);
        return null;
    }

    private String findBilibiliPackage() {
        String[] pkgs = {"tv.danmaku.bili", "com.bilibili.app.in"};
        for (String pkg : pkgs) {
            try {
                getPackageManager().getPackageInfo(pkg, 0);
                return pkg;
            } catch (Exception ignored) { }
        }
        return null;
    }

    private void openBilibili(String mid, String webUrl) {
        if (mid != null) {
            String[] pkgs = {"tv.danmaku.bili", "com.bilibili.app.in"};
            String[] links = {"bilibili://space/" + mid, "bilibili://user/space/" + mid};
            for (String pkg : pkgs) {
                for (String link : links) {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(link));
                        i.setPackage(pkg);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                        return;
                    } catch (Exception ignored) { }
                }
            }
        }
        String pkg = findBilibiliPackage();
        if (pkg != null) {
            openInBrowser(webUrl);
            return;
        }
        showBilibiliAppDialog(webUrl);
    }

    private void showBilibiliAppDialog(final String webUrl) {
        if (isFinishing()) return;
        new AlertDialog.Builder(this)
                .setTitle("未安装哔哩哔哩")
                .setMessage("没有检测到哔哩哔哩 App，是否用网页版打开？")
                .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                    }
                })
                .setPositiveButton("打开网页版", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openInBrowser(webUrl);
                    }
                })
                .show();
    }

    private void openInBrowser(String url) {
        try {
            Uri uri = Uri.parse(url);
            Intent web = new Intent(Intent.ACTION_VIEW, uri);
            web.addCategory(Intent.CATEGORY_BROWSABLE);
            Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/"));
            probe.addCategory(Intent.CATEGORY_BROWSABLE);
            ResolveInfo ri = getPackageManager().resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) {
                web.setPackage(ri.activityInfo.packageName);
            }
            startActivity(web);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) { }
        }
    }

    private void injectAppHistory() {
        String ver = "1.6.4";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) { }
        String html = "<h2 class=\"primary\">发展历程</h2>"
                + "<p style=\"font-size:12px;color:#8b9bb4;margin:-8px 0 16px\">风铃工作室 App · 当前版本 " + ver + "</p>"
                + "<div class=\"timeline\">"
                + "<div class=\"tl-item\"><span class=\"tl-dot\"></span><div class=\"tl-ver\">v1.0.0</div>"
                + "<div class=\"tl-title\">App 首版上线</div>"
                + "<div class=\"tl-desc\">官网内容装进原生外壳，支持 Android 7.0 及以上，带风铃图标与加载进度条。</div></div>"
                + "<div class=\"tl-item\"><span class=\"tl-dot\"></span><div class=\"tl-ver\">v1.1.0</div>"
                + "<div class=\"tl-title\">原生体验</div>"
                + "<div class=\"tl-desc\">加入原生启动页与底部导航栏；状态栏、导航栏、底栏跟随网页深浅色主题；隐藏网页自带菜单。</div></div>"
                + "<div class=\"tl-item\"><span class=\"tl-dot\"></span><div class=\"tl-ver\">v1.2.0</div>"
                + "<div class=\"tl-title\">B站联动</div>"
                + "<div class=\"tl-desc\">点击成员的 B站主页时优先拉起哔哩哔哩 App；未安装则弹出「取消 / 打开网页版」选择。</div></div>"
                + "<div class=\"tl-item\"><span class=\"tl-dot\"></span><div class=\"tl-ver\">v1.3.0</div>"
                + "<div class=\"tl-title\">App 专属更新日志</div>"
                + "<div class=\"tl-desc\">「发展历程」页改为 App 自己的版本记录，仅在此 App 内生效，官网保持原有的网站发展历程。</div></div>"
                + "<div class=\"tl-item\"><span class=\"tl-dot\"></span><div class=\"tl-ver\">v1.4.0</div>"
                + "<div class=\"tl-title\">B站 App 检测修复</div>"
                + "<div class=\"tl-desc\">修复已安装哔哩哔哩仍提示未安装的问题：直接尝试拉起 App，并补充 Android 11+ 的包可见性声明。</div></div>"
                + "<div class=\"tl-item\"><span class=\"tl-dot\"></span>"
                + "<div class=\"tl-ver\">v1.5.0</div>"
                + "<div class=\"tl-title\">下拉刷新与更新提醒</div>"
                + "<div class=\"tl-desc\">在页面顶部下拉即可刷新；启动时自动检查新版本，也可以在下面手动检查更新。</div></div>"
                + "</div>"
                + "<p style=\"margin:14px 0 0;font-size:12px;line-height:1.9\">开源代码："
                + "<a href=\"https://github.com/banye532/fengling-studio-website\" style=\"color:#0077cc;text-decoration:underline\">官网源码</a>"
                + " · <a href=\"https://github.com/banye532/fengling-studio-android\" style=\"color:#0077cc;text-decoration:underline\">App 源码</a></p>"
                + "<p style=\"margin:16px 0 0\"><button onclick=\"Android.checkUpdate()\" style=\"padding:9px 20px;border:none;border-radius:999px;background:#0077cc;color:#fff;font-size:13px;font-weight:600\">检查更新</button></p>"
                + "<div class=\"afd-link\"><a href=\"https://www.ifdian.net/a/banye-114514\" target=\"_blank\" "
                + "class=\"primary\" style=\"text-decoration:underline\">支持我们 → 爱发电</a></div>";
        String js = "(function(){var el=document.getElementById('history');"
                + "if(!el||el.getAttribute('data-app')==='1')return;"
                + "el.setAttribute('data-app','1');el.innerHTML=" + org.json.JSONObject.quote(html) + ";})()";
        webView.evaluateJavascript(js, null);
    }

    private void injectAppCss() {
        String js = "(function(){try{"
                + "var st=document.getElementById('fx-app-style');"
                + "if(!st){st=document.createElement('style');st.id='fx-app-style';"
                + "st.textContent='.menu-btn{display:none!important}.menu{display:none!important}';"
                + "document.head.appendChild(st);}"
                + "var send=function(){try{Android.setTheme(document.documentElement.getAttribute('data-theme')==='light');}catch(e){}};"
                + "if(!window.__fxThemeObs){var mo=new MutationObserver(send);"
                + "mo.observe(document.documentElement,{attributes:true,attributeFilter:['data-theme']});window.__fxThemeObs=mo;}"
                + "send();"
                + "}catch(e){}})()";
        webView.evaluateJavascript(js, null);
    }

    private void selectTab(int index, boolean navigate) {
        selectedTab = index;
        int accent = isLight ? LIGHT_ACCENT : DARK_ACCENT;
        for (int i = 0; i < tabTexts.length; i++) {
            boolean on = (i == index);
            tabTexts[i].setTextColor(on ? accent : (isLight ? 0xFF6B7280 : 0xFF8FA3C0));
            tabTexts[i].getPaint().setFakeBoldText(on);
            tabIndicators[i].setBackgroundColor(on ? accent : Color.TRANSPARENT);
        }
        if (navigate && webView != null) {
            if (index == NOVEL_TAB) {
                if (!isNovelUrl(webView.getUrl())) webView.loadUrl(NOVEL_URL);
            } else if (showingNovel || isNovelUrl(webView.getUrl())) {
                pendingTabIndex = index;
                webView.loadUrl(HOME);
            } else {
                String href = TAB_HREFS[index];
                String js = "(function(){var a=document.querySelector('.menu-link[href=\"" + href
                        + "\"]');if(a)a.click();window.scrollTo(0,0);})()";
                webView.evaluateJavascript(js, null);
            }
        }
    }

    private void applyTheme(boolean light) {
        isLight = light;
        int bg = light ? LIGHT_BG : DARK_BG;
        root.setBackgroundColor(bg);
        if (webView != null) webView.setBackgroundColor(bg);
        if (tabRow != null) tabRow.setBackgroundColor(light ? 0xFFFFFFFF : 0xFF0A0F1E);
        if (tabDivider != null) tabDivider.setBackgroundColor(light ? 0xFFE5E7EB : 0xFF1A2338);

        Window window = getWindow();
        window.setStatusBarColor(bg);
        window.setNavigationBarColor(bg);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0;
            if (Build.VERSION.SDK_INT >= 26) {
                flags |= light ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0;
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
        if (tabTexts != null) selectTab(selectedTab, false);
        if (progress != null) {
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(
                    light ? LIGHT_ACCENT : DARK_ACCENT));
            progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
        }
    }

    private void hidePullHint() {
        if (pullHint != null) {
            pullHint.setVisibility(View.GONE);
            pullHint.setAlpha(0f);
            pullHint.setTranslationY(0f);
        }
    }

    private String currentVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private int compareVersions(String a, String b) {
        String[] x = (a == null ? "0" : a).split("\\.");
        String[] y = (b == null ? "0" : b).split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = 0, yi = 0;
            try { if (i < x.length) xi = Integer.parseInt(x[i].replaceAll("[^0-9]", "")); } catch (Exception ignored) { }
            try { if (i < y.length) yi = Integer.parseInt(y[i].replaceAll("[^0-9]", "")); } catch (Exception ignored) { }
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }

    private String fetchText(String url) {
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL u = new java.net.URL(url);
            conn = (java.net.HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "FenglingStudioApp/" + currentVersion());
            conn.connect();
            if (conn.getResponseCode() != 200) return null;
            java.io.InputStream in = conn.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) > 0) bos.write(buf, 0, len);
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Exception ignored) { }
            }
        }
    }

    private void checkForUpdate(final boolean manual) {
        if (manual) Toast.makeText(this, "正在检查更新…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String json = fetchText("https://fengling-studio.surge.sh/version.json");
                if (json == null) {
                    if (manual) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, "检查更新失败，请检查网络", Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                    return;
                }
                try {
                    org.json.JSONObject o = new org.json.JSONObject(json);
                    final String remote = o.optString("version", "");
                    final String notes = o.optString("notes", "");
                    final String url = o.optString("url", "https://fengling-studio.surge.sh/app/?from=app");
                    final String apk = o.optString("apk", "");
                    final String cur = currentVersion();
                    if (compareVersions(remote, cur) <= 0) {
                        if (manual) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Toast.makeText(MainActivity.this, "已是最新版本 v" + cur, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                        return;
                    }
                    final android.content.SharedPreferences sp =
                            getSharedPreferences("fx", android.content.Context.MODE_PRIVATE);
                    if (!manual && remote.equals(sp.getString("prompted_version", ""))) return;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || installPromptVisible) return;
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("发现新版本 v" + remote)
                                    .setMessage(notes == null || notes.length() == 0 ? "有新版本可以更新" : notes)
                                    .setNegativeButton("稍后再说", null)
                                    .setPositiveButton("去更新", new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            startUpdate(apk, remote, url);
                                        }
                                    })
                                    .show();
                            sp.edit().putString("prompted_version", remote).apply();
                        }
                    });
                } catch (Exception e) {
                    if (manual) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, "检查更新失败", Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                }
            }
        }).start();
    }

    private boolean canInstallPackages() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return getPackageManager().canRequestPackageInstalls();
            } catch (Exception e) {
                return false;
            }
        }
        return true;
    }

    private void registerUpdateReceiver() {
        if (updateReceiver != null) return;
        updateReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) return;
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id != -1 && id == getStoredUpdateDownloadId()) {
                    checkDownloadResult(id);
                }
            }
        };
        try {
            IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(updateReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(updateReceiver, filter);
            }
        } catch (Exception ignored) { }
    }

    private long getStoredUpdateDownloadId() {
        return getSharedPreferences("fx", Context.MODE_PRIVATE).getLong("update_download_id", -1);
    }

    private void clearUpdateDownload() {
        updateDownloadId = -1;
        getSharedPreferences("fx", Context.MODE_PRIVATE).edit()
                .remove("update_download_id").remove("update_version").apply();
    }

    private int getDownloadStatus(long id) {
        DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (dm == null) return -1;
        Cursor c = null;
        try {
            c = dm.query(new DownloadManager.Query().setFilterById(id));
            if (c != null && c.moveToFirst()) {
                return c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS));
            }
        } catch (Exception ignored) { } finally {
            if (c != null) c.close();
        }
        return -1;
    }

    private void startUpdate(final String apkUrl, final String version, final String fallbackUrl) {
        if (apkUrl == null || apkUrl.length() == 0) {
            openInBrowser(fallbackUrl);
            return;
        }
        if (!canInstallPackages()) {
            pendingUpdateApk = apkUrl;
            pendingUpdateVersion = version;
            waitingInstallPermission = true;
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
                Toast.makeText(this, "请允许安装未知应用，返回后会自动下载更新", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                waitingInstallPermission = false;
                pendingUpdateApk = null;
                pendingUpdateVersion = null;
                Toast.makeText(this, "请手动打开下载页更新", Toast.LENGTH_SHORT).show();
                openInBrowser(fallbackUrl);
            }
            return;
        }

        final android.content.SharedPreferences sp = getSharedPreferences("fx", Context.MODE_PRIVATE);
        long oldId = getStoredUpdateDownloadId();
        String oldVersion = sp.getString("update_version", "");
        if (oldId != -1 && version.equals(oldVersion)) {
            int status = getDownloadStatus(oldId);
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                if (!installPromptVisible) {
                    installPromptVisible = true;
                    showInstallDialog(oldId, version);
                }
                return;
            }
            if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) {
                Toast.makeText(this, "正在下载更新，请稍候…", Toast.LENGTH_SHORT).show();
                return;
            }
            clearUpdateDownload();
        } else if (oldId != -1) {
            clearUpdateDownload();
        }

        try {
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (dm == null) throw new Exception("no download manager");
            String fileName = "fengling-studio-" + version.replaceAll("[^0-9A-Za-z._-]", "_") + ".apk";
            java.io.File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null) {
                java.io.File old = new java.io.File(dir, fileName);
                if (old.exists()) old.delete();
            }
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(apkUrl));
            request.setMimeType("application/vnd.android.package-archive");
            request.setTitle("风铃工作室 v" + version);
            request.setDescription("正在下载新版本");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, fileName);
            updateDownloadId = dm.enqueue(request);
            sp.edit().putLong("update_download_id", updateDownloadId)
                    .putString("update_version", version).apply();
            Toast.makeText(this, "开始下载更新，下载完成后点一下即可安装", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            clearUpdateDownload();
            Toast.makeText(this, "下载失败，请稍后重试", Toast.LENGTH_SHORT).show();
            openInBrowser(fallbackUrl);
        }
    }

    private void checkPendingUpdateDownload() {
        long id = getStoredUpdateDownloadId();
        if (id == -1) return;
        String storedVersion = getSharedPreferences("fx", Context.MODE_PRIVATE)
                .getString("update_version", "");
        if (compareVersions(storedVersion, currentVersion()) <= 0) {
            clearUpdateDownload();
            return;
        }
        int status = getDownloadStatus(id);
        if (status == DownloadManager.STATUS_SUCCESSFUL) {
            if (!installPromptVisible) {
                installPromptVisible = true;
                showInstallDialog(id, getSharedPreferences("fx", Context.MODE_PRIVATE)
                        .getString("update_version", ""));
            }
        } else if (status == DownloadManager.STATUS_FAILED || status == -1) {
            clearUpdateDownload();
        }
    }

    private void checkDownloadResult(long id) {
        int status = getDownloadStatus(id);
        if (status == DownloadManager.STATUS_SUCCESSFUL) {
            if (installPromptVisible) return;
            installPromptVisible = true;
            showInstallDialog(id, getSharedPreferences("fx", Context.MODE_PRIVATE)
                    .getString("update_version", ""));
        } else if (status == DownloadManager.STATUS_FAILED) {
            clearUpdateDownload();
            Toast.makeText(this, "更新下载失败，请稍后重试", Toast.LENGTH_SHORT).show();
        }
    }

    private void showInstallDialog(final long id, String version) {
        if (isFinishing()) return;
        String v = version == null || version.length() == 0 ? "" : " v" + version;
        new AlertDialog.Builder(this)
                .setTitle("新版本已下载")
                .setMessage("风铃工作室" + v + " 已下载完成，点击安装即可。")
                .setNegativeButton("稍后", null)
                .setPositiveButton("安装", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        installApk(id);
                    }
                })
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        installPromptVisible = false;
                        clearUpdateDownload();
                    }
                })
                .show();
    }

    private void installApk(long id) {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            Uri uri = dm == null ? null : dm.getUriForDownloadedFile(id);
            if (uri == null) {
                Toast.makeText(this, "安装包不可用，请重新下载", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            i.setClipData(ClipData.newRawUri("apk", uri));
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "无法启动安装，请重新下载", Toast.LENGTH_SHORT).show();
        }
    }

    private void hideSplash() {
        if (splash == null) return;
        final FrameLayout sp = splash;
        splash = null;
        sp.animate().alpha(0f).setDuration(260).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (root != null) root.removeView(sp);
            }
        }).start();
    }

    private void showOffline() {
        String html = "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;"
                + "font-family:system-ui,-apple-system,'PingFang SC','Microsoft YaHei',sans-serif;background:#eef3fb;color:#1c2433}"
                + ".box{text-align:center;padding:24px}.t{font-size:19px;font-weight:700;margin:0 0 8px}"
                + ".d{font-size:13px;color:#5c6677;margin:0 0 20px}"
                + "a{display:inline-block;padding:11px 26px;border-radius:999px;background:#3b82f6;color:#fff;"
                + "text-decoration:none;font-size:14px;font-weight:600}</style></head><body><div class='box'>"
                + "<p class='t'>网络连接不上</p><p class='d'>检查一下网络，然后再试一次</p>"
                + "<a href='javascript:Android.reload()'>重新加载</a></div></body></html>";
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    }

    public class Bridge {
        @JavascriptInterface
        public void reload() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    webView.loadUrl(HOME);
                }
            });
        }

        @JavascriptInterface
        public void checkUpdate() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    checkForUpdate(true);
                }
            });
        }

        @JavascriptInterface
        public void setTheme(final boolean light) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    applyTheme(light);
                }
            });
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (waitingInstallPermission) {
            waitingInstallPermission = false;
            final String apk = pendingUpdateApk;
            final String version = pendingUpdateVersion;
            pendingUpdateApk = null;
            pendingUpdateVersion = null;
            if (canInstallPackages()) {
                if (apk != null && apk.length() > 0) {
                    startUpdate(apk, version, "https://fengling-studio.surge.sh/app/?from=app");
                }
            } else {
                Toast.makeText(this, "需要允许安装未知应用才能自动更新", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (updateReceiver != null) {
            try { unregisterReceiver(updateReceiver); } catch (Exception ignored) { }
            updateReceiver = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
