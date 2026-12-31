package com.safar.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.safar.BuildConfig;
import com.safar.net.ApiClient;
import com.safar.net.SafarApiService;
import com.safar.net.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText usernameInput;
    private EditText passwordInput;
    private TextView serverUrlBadge;
    private Button signInButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);

        if (sessionManager.isLoggedIn()) {
            openMainNav();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 64, 48, 48);

        TextView title = new TextView(this);
        title.setText("SAFAR v3.3 Tourist Safety App");
        title.setTextSize(22f);
        root.addView(title);

        serverUrlBadge = new TextView(this);
        serverUrlBadge.setPadding(0, 12, 0, 24);
        if (BuildConfig.DEBUG) {
            updateServerBadge();
        } else {
            serverUrlBadge.setVisibility(View.GONE);
        }
        root.addView(serverUrlBadge);

        usernameInput = new EditText(this);
        usernameInput.setHint("Tourist Username");
        if (BuildConfig.DEBUG) {
            usernameInput.setText("tourist1");
        }
        root.addView(usernameInput);

        passwordInput = new EditText(this);
        passwordInput.setHint("Password");
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (BuildConfig.DEBUG) {
            passwordInput.setText("Safar@123");
        }
        root.addView(passwordInput);

        signInButton = new Button(this);
        signInButton.setText("Sign In");
        signInButton.setOnClickListener(v -> performLogin());
        root.addView(signInButton);

        if (BuildConfig.DEBUG) {
            Button switchServerBtn = new Button(this);
            switchServerBtn.setText("5-Sec Hotspot / LAN Server URL Switcher");
            switchServerBtn.setOnClickListener(v -> showLanUrlDialog());
            root.addView(switchServerBtn);
        }

        setContentView(root);
    }

    private void updateServerBadge() {
        serverUrlBadge.setText("Backend: " + sessionManager.getBaseUrl());
    }

    private void showLanUrlDialog() {
        EditText urlEdit = new EditText(this);
        urlEdit.setText(sessionManager.getBaseUrl());
        new AlertDialog.Builder(this)
                .setTitle("Configure Hotspot / Cloudflared Backend URL")
                .setView(urlEdit)
                .setPositiveButton("Save", (d, w) -> {
                    sessionManager.setBaseUrl(urlEdit.getText().toString());
                    ApiClient.reset();
                    updateServerBadge();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performLogin() {
        String u = usernameInput.getText().toString().trim();
        String p = passwordInput.getText().toString();
        if (u.isEmpty() || p.isEmpty()) {
            Toast.makeText(this, "Enter username and password", Toast.LENGTH_SHORT).show();
            return;
        }
        signInButton.setEnabled(false);

        ApiClient.get(this).login(new SafarApiService.LoginRequest(u, p))
                .enqueue(new Callback<SafarApiService.LoginResponse>() {
                    @Override
                    public void onResponse(Call<SafarApiService.LoginResponse> call,
                                           Response<SafarApiService.LoginResponse> response) {
                        signInButton.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null) {
                            SafarApiService.LoginResponse body = response.body();
                            sessionManager.saveAuthSession(body.token, body.username, body.role);
                            openMainNav();
                        } else {
                            Toast.makeText(LoginActivity.this, "Sign-in failed (HTTP " + response.code() + ")", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<SafarApiService.LoginResponse> call, Throwable t) {
                        signInButton.setEnabled(true);
                        Toast.makeText(LoginActivity.this, "Network error during sign-in: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void openMainNav() {
        Intent intent = new Intent(this, MainNavActivity.class);
        startActivity(intent);
        finish();
    }
}
