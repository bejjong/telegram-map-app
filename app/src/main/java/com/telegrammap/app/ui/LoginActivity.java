package com.telegrammap.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.telegrammap.app.api.TelegramClient;
import com.telegrammap.app.databinding.ActivityLoginBinding;
import com.telegrammap.app.util.Prefs;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private Step currentStep = Step.API_KEYS;

    enum Step { API_KEYS, PHONE, CODE, PASSWORD, DONE }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        showApiKeyStep();
    }

    // ── Step 1: API 키 입력 ──────────────────────────────────

    private void showApiKeyStep() {
        currentStep = Step.API_KEYS;
        binding.stepTitle.setText("API 키 설정");
        binding.stepDesc.setText(
            "텔레그램 API ID / Hash 와\n카카오 REST API 키를 입력하세요.\n\n" +
            "• Telegram: https://my.telegram.org\n" +
            "• Kakao: https://developers.kakao.com\n" +
            "• Naver: https://console.ncloud.com"
        );

        binding.layoutApiKeys.setVisibility(View.VISIBLE);
        binding.layoutPhone.setVisibility(View.GONE);
        binding.layoutCode.setVisibility(View.GONE);
        binding.layoutPassword.setVisibility(View.GONE);

        // 저장된 값 복원
        binding.etApiId.setText(Prefs.get(this, Prefs.KEY_TG_API_ID, ""));
        binding.etApiHash.setText(Prefs.get(this, Prefs.KEY_TG_API_HASH, ""));
        binding.etKakaoKey.setText(Prefs.get(this, Prefs.KEY_KAKAO_API_KEY, ""));
        binding.etNaverKey.setText(Prefs.get(this, Prefs.KEY_NAVER_CLIENT_ID, ""));

        binding.btnNext.setText("다음");
        binding.btnNext.setOnClickListener(v -> onApiKeyNext());
    }

    private void onApiKeyNext() {
        String apiId   = binding.etApiId.getText().toString().trim();
        String apiHash = binding.etApiHash.getText().toString().trim();
        String kakaoKey = binding.etKakaoKey.getText().toString().trim();
        String naverKey = binding.etNaverKey.getText().toString().trim();

        if (apiId.isEmpty() || apiHash.isEmpty() || kakaoKey.isEmpty() || naverKey.isEmpty()) {
            Toast.makeText(this, "모든 항목을 입력해주세요", Toast.LENGTH_SHORT).show();
            return;
        }

        Prefs.set(this, Prefs.KEY_TG_API_ID, apiId);
        Prefs.set(this, Prefs.KEY_TG_API_HASH, apiHash);
        Prefs.set(this, Prefs.KEY_KAKAO_API_KEY, kakaoKey);
        Prefs.set(this, Prefs.KEY_NAVER_CLIENT_ID, naverKey);

        // Telegram 초기화
        binding.btnNext.setEnabled(false);
        TelegramClient.init(this, apiId, apiHash, state -> {
            runOnUiThread(() -> {
                binding.btnNext.setEnabled(true);
                switch (state) {
                    case WAIT_PHONE: showPhoneStep(); break;
                    case READY:      onAuthDone();    break;
                    default: break;
                }
            });
        });
    }

    // ── Step 2: 전화번호 ────────────────────────────────────

    private void showPhoneStep() {
        currentStep = Step.PHONE;
        binding.stepTitle.setText("전화번호 입력");
        binding.stepDesc.setText("텔레그램에 등록된 전화번호를 입력하세요\n(예: +821012345678)");

        binding.layoutApiKeys.setVisibility(View.GONE);
        binding.layoutPhone.setVisibility(View.VISIBLE);
        binding.layoutCode.setVisibility(View.GONE);
        binding.layoutPassword.setVisibility(View.GONE);

        binding.btnNext.setText("인증코드 전송");
        binding.btnNext.setOnClickListener(v -> onPhoneNext());
    }

    private void onPhoneNext() {
        String phone = binding.etPhone.getText().toString().trim();
        if (phone.isEmpty()) {
            Toast.makeText(this, "전화번호를 입력하세요", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnNext.setEnabled(false);
        TelegramClient.sendPhone(phone, new TelegramClient.SimpleCallback<Void>() {
            @Override
            public void onResult(Void result) {
                runOnUiThread(() -> {
                    binding.btnNext.setEnabled(true);
                    showCodeStep();
                });
            }
            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    binding.btnNext.setEnabled(true);
                    Toast.makeText(LoginActivity.this, "오류: " + error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    // ── Step 3: 인증 코드 ───────────────────────────────────

    private void showCodeStep() {
        currentStep = Step.CODE;
        binding.stepTitle.setText("인증 코드 입력");
        binding.stepDesc.setText("텔레그램 앱으로 받은 인증 코드를 입력하세요");

        binding.layoutPhone.setVisibility(View.GONE);
        binding.layoutCode.setVisibility(View.VISIBLE);

        binding.btnNext.setText("확인");
        binding.btnNext.setEnabled(true);
        binding.btnNext.setOnClickListener(v -> onCodeNext());
    }

    private void onCodeNext() {
        String code = binding.etCode.getText().toString().trim();
        if (code.isEmpty()) return;

        binding.btnNext.setEnabled(false);
        TelegramClient.sendCode(code, new TelegramClient.SimpleCallback<Void>() {
            @Override
            public void onResult(Void result) {
                runOnUiThread(() -> {
                    binding.btnNext.setEnabled(true);
                    // READY 상태는 TelegramClient init 콜백이 처리
                });
            }
            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    binding.btnNext.setEnabled(true);
                    if (error.contains("PASSWORD")) {
                        showPasswordStep();
                    } else {
                        Toast.makeText(LoginActivity.this, "코드 오류: " + error, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    // ── Step 4: 2단계 비밀번호 (있는 경우) ─────────────────

    private void showPasswordStep() {
        currentStep = Step.PASSWORD;
        binding.stepTitle.setText("2단계 인증");
        binding.stepDesc.setText("텔레그램 2단계 인증 비밀번호를 입력하세요");

        binding.layoutCode.setVisibility(View.GONE);
        binding.layoutPassword.setVisibility(View.VISIBLE);

        binding.btnNext.setText("로그인");
        binding.btnNext.setEnabled(true);
        binding.btnNext.setOnClickListener(v -> {
            String pw = binding.etPassword.getText().toString().trim();
            if (pw.isEmpty()) return;

            binding.btnNext.setEnabled(false);
            TelegramClient.sendPassword(pw, new TelegramClient.SimpleCallback<Void>() {
                @Override public void onResult(Void r) { /* READY 콜백이 처리 */ }
                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        binding.btnNext.setEnabled(true);
                        Toast.makeText(LoginActivity.this, "비밀번호 오류: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            });
        });
    }

    // ── 완료 ────────────────────────────────────────────────

    private void onAuthDone() {
        Prefs.setBool(this, Prefs.KEY_TG_LOGGED_IN, true);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
