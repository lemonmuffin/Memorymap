package com.example.memorymap;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

public class SettingActivity extends AppCompatActivity {
    private static final String TAG = "SettingActivity";
    private SharedPreferences prefs;
    private String userEmail;
    private GoogleSignInClient mGoogleSignInClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setting);
        Log.d(TAG, "SettingActivity 시작");

        // SharedPreferences 및 userEmail 초기화
        userEmail = getIntent().getStringExtra("userEmail");
        if (userEmail == null) {
            userEmail = "default_user";
            Log.w(TAG, "userEmail이 null이거나 비어있음. default_user 사용");
        }
        prefs = getSharedPreferences("MemoryMapPrefs", MODE_PRIVATE);

        // Google Sign-In 클라이언트 초기화
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .build();
        mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

        // 뒤로 가기 버튼 초기화
        Button btnBack = findViewById(R.id.btnBack);
        if (btnBack == null) {
            Log.e(TAG, "btnBack 초기화 실패");
            return;
        }

        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(SettingActivity.this, MapsActivity.class);
            intent.putExtra("userEmail", userEmail);
            startActivity(intent);
            finish();
            Log.d(TAG, "MapsActivity로 전환");
        });

        // 마커 리스트 버튼 초기화
        Button btnList = findViewById(R.id.btnList);
        if (btnList == null) {
            Log.e(TAG, "btnList 초기화 실패");
            return;
        }

        btnList.setOnClickListener(v -> {
            ArrayList<String> markerNames = getMarkerNames();
            if (markerNames.isEmpty()) {
                new AlertDialog.Builder(this)
                        .setTitle("마커 리스트")
                        .setMessage("현재 지도에 마커가 없습니다.")
                        .setPositiveButton("확인", null)
                        .show();
                Log.d(TAG, "마커 목록 비어있음");
                return;
            }

            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, markerNames);
            new AlertDialog.Builder(this)
                    .setTitle("마커 리스트")
                    .setAdapter(adapter, (dialog, which) -> {
                        String selectedMarker = markerNames.get(which);
                        Intent intent = new Intent(SettingActivity.this, MapsActivity.class);
                        intent.putExtra("userEmail", userEmail);
                        intent.putExtra("selectedMarker", selectedMarker);
                        startActivity(intent);
                        finish();
                        Log.d(TAG, "선택된 마커: " + selectedMarker + ", MapsActivity로 전환");
                    })
                    .setNegativeButton("취소", null)
                    .show();
            Log.d(TAG, "마커 리스트 다이얼로그 표시");
        });

        // 로그아웃 버튼 초기화
        Button btnLogout = findViewById(R.id.btnLogout);
        if (btnLogout == null) {
            Log.e(TAG, "btnLogout 초기화 실패");
            return;
        }

        btnLogout.setOnClickListener(v -> {
            // 로그아웃 확인 다이얼로그 표시
            new AlertDialog.Builder(this)
                    .setTitle("로그아웃")
                    .setMessage("정말 로그아웃 하시겠습니까?")
                    .setPositiveButton("확인", (dialog, which) -> {
                        // 구글 로그아웃
                        mGoogleSignInClient.signOut().addOnCompleteListener(this, task -> {
                            // SharedPreferences 데이터 초기화
                            SharedPreferences.Editor editor = prefs.edit();
                            editor.remove(userEmail + "_markers");
                            editor.apply();
                            Log.d(TAG, "사용자 마커 데이터 초기화: " + userEmail);

                            // MainActivity로 이동 (액티비티 스택 초기화)
                            Intent intent = new Intent(SettingActivity.this, MainActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                            Toast.makeText(this, "로그아웃 성공", Toast.LENGTH_SHORT).show();
                            Log.d(TAG, "로그아웃 완료, MainActivity로 전환");
                        });
                        Log.d(TAG, "로그아웃 확인 선택");
                    })
                    .setNegativeButton("취소", (dialog, which) -> {
                        dialog.dismiss();
                        Log.d(TAG, "로그아웃 취소");
                    })
                    .show();
        });
    }

    // SharedPreferences에서 마커 이름 목록 가져오기
    private ArrayList<String> getMarkerNames() {
        ArrayList<String> markerNames = new ArrayList<>();
        try {
            String markersJson = prefs.getString(userEmail + "_markers", "[]");
            JSONArray markersArray = new JSONArray(markersJson);
            for (int i = 0; i < markersArray.length(); i++) {
                JSONObject marker = markersArray.getJSONObject(i);
                String title = marker.getString("title");
                markerNames.add(title);
            }
            Log.d(TAG, "마커 이름 목록: " + markerNames);
        } catch (JSONException e) {
            Log.e(TAG, "마커 이름 목록 가져오기 실패: " + e.getMessage());
        }
        return markerNames;
    }
}