package com.example.memorymap;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentActivity;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class MapsActivity extends FragmentActivity implements OnMapReadyCallback {

    private Map<String, String> placeMemos = new HashMap<>();
    private Map<String, Marker> markerMap = new HashMap<>();
    private GoogleMap mMap;
    private TextView placeNameText;
    private TextView placeRatingText;
    private Button btnClose;
    private Button btnAddMemo;
    private Button btnDeleteMemo;
    private ImageButton btnSettings;
    private String userEmail;
    private SharedPreferences prefs;
    private static final String TAG = "MapsActivity";
    private BottomSheetDialog bottomSheetDialog;
    private View bottomSheetView;
    private FusedLocationProviderClient fusedLocationClient;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 100;
    private static final float DEFAULT_ZOOM = 15f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate 시작");
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_maps);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.map), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        userEmail = getIntent().getStringExtra("userEmail");
        if (userEmail == null) {
            userEmail = "default_user";
            Log.w(TAG, "userEmail이 null이거나 비어있음. default_user 사용");
        }

        prefs = getSharedPreferences("MemoryMapPrefs", MODE_PRIVATE);
        Log.d(TAG, "SharedPreferences 초기화 완료");

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        } else {
            Log.e(TAG, "mapFragment가 null입니다!");
            Toast.makeText(this, "지도 로드 실패", Toast.LENGTH_SHORT).show();
            return;
        }

        bottomSheetView = getLayoutInflater().inflate(R.layout.bottom_sheet, null);
        placeNameText = bottomSheetView.findViewById(R.id.placeName);
        placeRatingText = bottomSheetView.findViewById(R.id.placeRating);
        btnClose = bottomSheetView.findViewById(R.id.btnClose);
        btnAddMemo = bottomSheetView.findViewById(R.id.btnAddMemo);
        btnDeleteMemo = bottomSheetView.findViewById(R.id.btnDeleteMemo);
        btnSettings = findViewById(R.id.btnSettings);

        if (placeNameText == null || placeRatingText == null || btnAddMemo == null || btnClose == null || btnDeleteMemo == null || btnSettings == null) {
            Log.e(TAG, "UI 요소 초기화 실패");
            Toast.makeText(this, "UI 초기화 오류", Toast.LENGTH_SHORT).show();
            return;
        }
        Log.d(TAG, "바텀 시트 및 설정 버튼 초기화 완료");

        bottomSheetDialog = new BottomSheetDialog(this);
        bottomSheetDialog.setContentView(bottomSheetView);

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(MapsActivity.this, SettingActivity.class);
            intent.putExtra("userEmail", userEmail);
            startActivity(intent);
            Log.d(TAG, "SettingActivity로 전환");
        });
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        if (mMap == null) {
            Log.e(TAG, "GoogleMap 객체가 null입니다!");
            Toast.makeText(this, "지도 초기화 실패", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
        }

        getCurrentLocation();

        mMap.setOnMarkerClickListener(marker -> {
            if (marker == null || marker.getTitle() == null) {
                Log.e(TAG, "마커 또는 마커 제목이 null입니다!");
                Toast.makeText(this, "마커 오류", Toast.LENGTH_SHORT).show();
                return false;
            }

            String placeName = marker.getTitle();
            String memo = placeMemos.get(placeName);

            placeNameText.setText(placeName);
            placeRatingText.setText(memo != null ? memo : "기록 없음");
            Log.d(TAG, "마커 클릭: " + placeName + ", 메모: " + (memo != null ? memo : "없음"));

            btnClose.setOnClickListener(v -> {
                bottomSheetDialog.dismiss();
                Log.d(TAG, "바텀 시트 닫힘");
            });

            btnAddMemo.setOnClickListener(v -> showMemoInputDialog(placeName, marker.getPosition()));

            btnDeleteMemo.setOnClickListener(v -> {
                deleteMarkerAndMemo(placeName);
                bottomSheetDialog.dismiss();
                Toast.makeText(this, "마커와 기록이 삭제되었습니다.", Toast.LENGTH_SHORT).show();
            });

            if (!bottomSheetDialog.isShowing()) {
                bottomSheetDialog.show();
                Log.d(TAG, "바텀 시트 표시됨");
            }

            return true;
        });

        mMap.setOnMapClickListener(latLng -> {
            Log.d(TAG, "지도 클릭: " + latLng.toString());
            AlertDialog.Builder builder = new AlertDialog.Builder(MapsActivity.this);
            builder.setTitle("새 장소 추가");

            final EditText inputPlaceName = new EditText(MapsActivity.this);
            inputPlaceName.setHint("장소 이름을 입력하세요");
            builder.setView(inputPlaceName);

            builder.setPositiveButton("확인", (dialog, which) -> {
                String placeName = inputPlaceName.getText().toString().trim();
                if (!placeName.isEmpty()) {
                    Marker marker = mMap.addMarker(new MarkerOptions().position(latLng).title(placeName));
                    markerMap.put(placeName, marker);
                    saveMarker(latLng, placeName, null);
                    Log.d(TAG, "마커 추가됨: " + placeName);
                    Toast.makeText(MapsActivity.this, "마커 추가됨: " + placeName, Toast.LENGTH_SHORT).show();
                } else {
                    Log.w(TAG, "장소 이름이 비어있음");
                    Toast.makeText(MapsActivity.this, "장소 이름을 입력하세요", Toast.LENGTH_SHORT).show();
                }
            });

            builder.setNegativeButton("취소", null);
            builder.show();
        });

        loadMarkersAndMemos();

        // SettingActivity에서 전달된 마커 처리
        String selectedMarker = getIntent().getStringExtra("selectedMarker");
        if (selectedMarker != null) {
            moveToMarker(selectedMarker);
        }
    }

    private void getCurrentLocation() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
            return;
        }

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, DEFAULT_ZOOM));
                        Log.d(TAG, "현재 위치: " + currentLocation);
                        Marker marker = mMap.addMarker(new MarkerOptions().position(currentLocation).title("현재 위치"));
                        markerMap.put("현재 위치", marker);
                    } else {
                        LatLng seoul = new LatLng(37.5665, 126.9780);
                        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(seoul, DEFAULT_ZOOM));
                        Marker marker = mMap.addMarker(new MarkerOptions().position(seoul).title("서울"));
                        markerMap.put("서울", marker);
                        Log.w(TAG, "위치를 가져오지 못함, 기본 위치(서울)로 이동");
                        Toast.makeText(this, "위치를 가져올 수 없습니다. 서울로 이동합니다.", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "위치 가져오기 실패: " + e.getMessage());
                    LatLng seoul = new LatLng(37.5665, 126.9780);
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(seoul, DEFAULT_ZOOM));
                    Marker marker = mMap.addMarker(new MarkerOptions().position(seoul).title("서울"));
                    markerMap.put("서울", marker);
                    Toast.makeText(this, "위치 가져오기 실패: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) {
                    mMap.setMyLocationEnabled(true);
                    getCurrentLocation();
                }
            } else {
                LatLng seoul = new LatLng(37.5665, 126.9780);
                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(seoul, DEFAULT_ZOOM));
                Marker marker = mMap.addMarker(new MarkerOptions().position(seoul).title("서울"));
                markerMap.put("서울", marker);
                Toast.makeText(this, "위치 권한이 필요합니다. 기본 위치(서울)로 이동합니다.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showMemoInputDialog(String placeName, LatLng position) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(placeName);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(16, 16, 16, 16);

        final EditText inputMemo = new EditText(this);
        inputMemo.setHint("메모를 입력하세요");
        layout.addView(inputMemo);

        final RatingBar ratingBar = new RatingBar(this);
        ratingBar.setNumStars(5);
        ratingBar.setStepSize(1.0f);
        ratingBar.setRating(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 16, 0, 16);
        ratingBar.setLayoutParams(params);
        layout.addView(ratingBar);

        builder.setView(layout);

        builder.setPositiveButton("저장", (dialog, which) -> {
            String inputMemoText = inputMemo.getText().toString().trim();
            float rating = ratingBar.getRating();
            if (rating < 1.0f) {
                Toast.makeText(this, "별점을 1점 이상 선택하세요", Toast.LENGTH_SHORT).show();
                return;
            }
            String finalMemo = "⭐ " + (int) rating + "점\n" + inputMemoText;

            placeMemos.put(placeName, finalMemo);
            placeRatingText.setText(finalMemo);
            saveMarker(position, placeName, finalMemo);
            Log.d(TAG, "메모 저장됨: " + placeName + ", 별점: " + rating + ", 메모: " + inputMemoText);
            Toast.makeText(this, "기록 저장됨!", Toast.LENGTH_SHORT).show();
            bottomSheetDialog.dismiss();
        });

        builder.setNegativeButton("취소", null);
        builder.show();
    }

    private void saveMarker(LatLng latLng, String title, String memo) {
        try {
            String markersJson = prefs.getString(userEmail + "_markers", "[]");
            JSONArray markersArray = new JSONArray(markersJson);
            Log.d(TAG, "기존 마커 데이터: " + markersJson);

            boolean updated = false;
            for (int i = 0; i < markersArray.length(); i++) {
                JSONObject marker = markersArray.getJSONObject(i);
                if (marker.getString("title").equals(title)) {
                    marker.put("lat", latLng.latitude);
                    marker.put("lng", latLng.longitude);
                    if (memo != null && !memo.isEmpty()) {
                        marker.put("memo", memo);
                    } else {
                        marker.remove("memo");
                    }
                    updated = true;
                    Log.d(TAG, "마커 업데이트: " + title);
                    break;
                }
            }

            if (!updated) {
                JSONObject newMarker = new JSONObject();
                newMarker.put("lat", latLng.latitude);
                newMarker.put("lng", latLng.longitude);
                newMarker.put("title", title);
                if (memo != null && !memo.isEmpty()) {
                    newMarker.put("memo", memo);
                }
                markersArray.put(newMarker);
                Log.d(TAG, "새 마커 추가: " + title);
            }

            SharedPreferences.Editor editor = prefs.edit();
            editor.putString(userEmail + "_markers", markersArray.toString());
            editor.apply();
            Log.d(TAG, "마커 저장 성공: " + markersArray.toString());
        } catch (JSONException e) {
            Log.e(TAG, "마커 저장 실패: " + e.getMessage());
            e.printStackTrace();
            Toast.makeText(this, "저장 실패: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadMarkersAndMemos() {
        try {
            String markersJson = prefs.getString(userEmail + "_markers", "[]");
            JSONArray markersArray = new JSONArray(markersJson);
            Log.d(TAG, "불러온 마커 데이터: " + markersJson);

            placeMemos.clear();
            mMap.clear();
            markerMap.clear();

            for (int i = 0; i < markersArray.length(); i++) {
                JSONObject marker = markersArray.getJSONObject(i);
                double lat = marker.getDouble("lat");
                double lng = marker.getDouble("lng");
                String title = marker.getString("title");
                String memo = marker.optString("memo", null);

                LatLng latLng = new LatLng(lat, lng);
                Marker mapMarker = mMap.addMarker(new MarkerOptions().position(latLng).title(title));
                markerMap.put(title, mapMarker);
                if (memo != null && !memo.isEmpty()) {
                    placeMemos.put(title, memo);
                }
                Log.d(TAG, "마커 불러옴: " + title + ", 좌표: " + latLng + ", 메모: " + (memo != null ? memo : "없음"));
            }
        } catch (JSONException e) {
            Log.e(TAG, "마커 불러오기 실패: " + e.getMessage());
            e.printStackTrace();
            Toast.makeText(this, "불러오기 실패: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteMarkerAndMemo(String placeName) {
        try {
            placeMemos.remove(placeName);
            Log.d(TAG, "placeMemos에서 메모 제거: " + placeName);

            String markersJson = prefs.getString(userEmail + "_markers", "[]");
            JSONArray markersArray = new JSONArray(markersJson);
            JSONArray newMarkersArray = new JSONArray();

            for (int i = 0; i < markersArray.length(); i++) {
                JSONObject marker = markersArray.getJSONObject(i);
                if (!marker.getString("title").equals(placeName)) {
                    newMarkersArray.put(marker);
                }
            }

            SharedPreferences.Editor editor = prefs.edit();
            editor.putString(userEmail + "_markers", newMarkersArray.toString());
            editor.apply();
            Log.d(TAG, "마커 삭제 후 저장: " + newMarkersArray.toString());

            Marker marker = markerMap.get(placeName);
            if (marker != null) {
                marker.remove();
                markerMap.remove(placeName);
                Log.d(TAG, "지도에서 마커 제거: " + placeName);
            } else {
                Log.w(TAG, "마커를 찾을 수 없음: " + placeName);
            }
        } catch (JSONException e) {
            Log.e(TAG, "마커 삭제 실패: " + e.getMessage());
            e.printStackTrace();
            Toast.makeText(this, "삭제 실패: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // 마커 위치로 지도 이동
    private void moveToMarker(String markerTitle) {
        Marker marker = markerMap.get(markerTitle);
        if (marker != null) {
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(marker.getPosition(), DEFAULT_ZOOM));
            marker.showInfoWindow(); // 마커 정보 창 표시
            Log.d(TAG, "마커로 이동: " + markerTitle + ", 위치: " + marker.getPosition());
        } else {
            // markerMap에 없으면 SharedPreferences에서 위치 조회
            try {
                String markersJson = prefs.getString(userEmail + "_markers", "[]");
                JSONArray markersArray = new JSONArray(markersJson);
                for (int i = 0; i < markersArray.length(); i++) {
                    JSONObject markerObj = markersArray.getJSONObject(i);
                    if (markerObj.getString("title").equals(markerTitle)) {
                        double lat = markerObj.getDouble("lat");
                        double lng = markerObj.getDouble("lng");
                        LatLng latLng = new LatLng(lat, lng);
                        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, DEFAULT_ZOOM));
                        Log.d(TAG, "SharedPreferences에서 마커로 이동: " + markerTitle + ", 위치: " + latLng);
                        return;
                    }
                }
            } catch (JSONException e) {
                Log.e(TAG, "마커 위치 조회 실패: " + e.getMessage());
            }
            Toast.makeText(this, "마커를 찾을 수 없습니다: " + markerTitle, Toast.LENGTH_SHORT).show();
            Log.w(TAG, "마커를 찾을 수 없음: " + markerTitle);
        }
    }
}