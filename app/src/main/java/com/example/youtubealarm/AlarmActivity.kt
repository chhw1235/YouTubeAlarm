package com.example.youtubealarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.example.youtubealarm.databinding.ActivityAlarmBinding

class AlarmActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // 1. 화면 켜기 및 잠금 화면 위에 표시 (최신 OS 대응)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        // 2. 알람 해제 버튼 클릭 시 서비스 종료 및 화면 닫기
        binding.btnDismissAlarm.setOnClickListener {
            val serviceIntent = Intent(this, AlarmService::class.java)
            stopService(serviceIntent)
            finish()
        }
        
        // 다시 알림 (Snooze) 기능 - 일단 현재는 UI 처리만 하고 닫음
        binding.btnSnooze.setOnClickListener {
            // 실제 구현 시 5분 뒤 다시 AlarmManager 예약 코드가 들어가야 함
            val serviceIntent = Intent(this, AlarmService::class.java)
            stopService(serviceIntent)
            finish()
        }

        // 3. 몰입 모드(전체 화면) 설정
        hideSystemUI()

        // 4. WebView 설정 및 YouTube 자동 재생
        setupWebView()
    }

    private fun hideSystemUI() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val controller = window.insetsController
            if (controller != null) {
                controller.hide(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
        }
    }

    private fun setupWebView() {
        val prefs = getSharedPreferences("AlarmPrefs", Context.MODE_PRIVATE)
        val videoId = prefs.getString("YOUTUBE_VIDEO_ID", "M7lc1UVf-VE") // 기본값

        binding.webViewYouTube.apply {
            webChromeClient = android.webkit.WebChromeClient()
            settings.apply {
                javaScriptEnabled = true
                mediaPlaybackRequiresUserGesture = false // 사용자 터치 없이 자동 재생 허용
                domStorageEnabled = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
            }

            // IFrame API(퍼가기) 대신 모바일 YouTube 웹페이지를 직접 로드하여 152 에러 원천 차단
            webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    // 페이지 로드 후 거슬리는 UI(헤더, 추천영상 등)를 숨기고 비디오 강제 재생하는 JS 주입
                    val js = """
                        javascript:(function() {
                            try {
                                var header = document.querySelector('ytm-header-bar');
                                if(header) header.style.display = 'none';
                                
                                var related = document.querySelector('ytm-item-section-renderer');
                                if(related) related.style.display = 'none';
                                
                                var video = document.querySelector('video');
                                if(video) {
                                    video.muted = false; // 음소거 해제
                                    video.volume = 1.0;  // 볼륨 최대
                                    video.play();
                                }
                            } catch(e) {}
                        })()
                    """.trimIndent()
                    view?.evaluateJavascript(js, null)
                }
            }
        }

        // 모바일 웹 URL 로드 (퍼가기 차단된 공식 뮤직비디오 등도 무조건 재생됨)
        val targetUrl = "https://m.youtube.com/watch?v=$videoId"
        binding.webViewYouTube.loadUrl(targetUrl)
    }
}
