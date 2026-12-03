package com.example.mahila.ui.profile;

import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.mahila.AppPreferences;
import com.example.mahila.DatabaseHelper;
import com.example.mahila.R;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.google.android.material.imageview.ShapeableImageView;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class ProfileFragment extends Fragment {

    private EditText etName, etPhone, etAge, etDob, etWeight, etHeight, etBlood, etCity, etConditions, etNotes;
    private ShapeableImageView imgAvatar;
    private Button btnChangePhoto;

    private TokenManager tokenManager;
    private AppPreferences appPreferences;
    private DatabaseHelper dbHelper;

    private ActivityResultLauncher<PickVisualMediaRequest> pickMedia;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickMedia = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) {
                saveProfileImage(uri);
            }
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_profile, container, false);

        tokenManager = new TokenManager(requireContext());
        appPreferences = new AppPreferences(requireContext());
        dbHelper = new DatabaseHelper(requireContext());

        imgAvatar      = root.findViewById(R.id.img_profile_avatar);
        btnChangePhoto = root.findViewById(R.id.btn_change_photo);

        etName       = root.findViewById(R.id.et_profile_name);
        etPhone      = root.findViewById(R.id.et_profile_phone);
        etAge        = root.findViewById(R.id.et_profile_age);
        etDob        = root.findViewById(R.id.et_profile_dob);
        etWeight     = root.findViewById(R.id.et_profile_weight);
        etHeight     = root.findViewById(R.id.et_profile_height);
        etBlood      = root.findViewById(R.id.et_profile_blood);
        etCity       = root.findViewById(R.id.et_profile_city);
        etConditions = root.findViewById(R.id.et_profile_conditions);
        etNotes      = root.findViewById(R.id.et_profile_notes);

        setOptionalText(etName, tokenManager.getUserName());

        Button btnSave = root.findViewById(R.id.btn_save_profile);
        if (btnSave != null) btnSave.setOnClickListener(v -> saveProfile());

        if (btnChangePhoto != null) {
            btnChangePhoto.setOnClickListener(v -> {
                pickMedia.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
            });
        }

        displayAvatar();
        loadProfileLocal();
        loadProfileRemote();

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        displayAvatar();
    }

    private void saveProfileImage(Uri uri) {
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) {
            email = "guest_user";
        }

        try {
            InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (inputStream != null) inputStream.close();

            if (bitmap != null) {
                int maxDimension = 768;
                float factor = Math.min(1f, maxDimension / (float) Math.max(bitmap.getWidth(), bitmap.getHeight()));
                if (factor < 1f) {
                    Bitmap scaled = Bitmap.createScaledBitmap(bitmap, Math.round(bitmap.getWidth() * factor), Math.round(bitmap.getHeight() * factor), true);
                    if (scaled != bitmap) bitmap.recycle();
                    bitmap = scaled;
                }
                String safeFilename = "avatar_" + email.replaceAll("[^a-zA-Z0-9]", "_") + ".jpg";
                File avatarFile = new File(requireContext().getFilesDir(), safeFilename);

                FileOutputStream fos = new FileOutputStream(avatarFile);
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos);
                fos.flush();
                fos.close();

                appPreferences.saveProfileImagePath(email, avatarFile.getAbsolutePath());
                syncProfilePhoto(avatarFile);
                Toast.makeText(requireContext(), "Profile picture updated!", Toast.LENGTH_SHORT).show();
                displayAvatar();
            }
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Failed to save profile picture", Toast.LENGTH_SHORT).show();
        }
    }

    private void displayAvatar() {
        if (imgAvatar == null) return;

        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) email = "guest_user";

        String path = appPreferences.getProfileImagePath(email);
        if (path != null && !path.isEmpty()) {
            File file = new File(path);
            if (file.exists()) {
                Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bitmap != null) {
                    imgAvatar.setImageBitmap(bitmap);
                    imgAvatar.setPadding(0, 0, 0, 0);
                    imgAvatar.setImageTintList(null);
                    return;
                }
            }
        }

        // Fallback vector icon
        imgAvatar.setImageResource(R.drawable.ic_person);
        int paddingDp = (int) (16 * getResources().getDisplayMetrics().density);
        imgAvatar.setPadding(paddingDp, paddingDp, paddingDp, paddingDp);
        imgAvatar.setImageTintList(ContextCompat.getColorStateList(requireContext(), R.color.deep_plum));
    }

    private void loadProfileLocal() {
        String email = tokenManager.getUserEmail();
        if (email == null || email.isEmpty()) return;

        try (Cursor cursor = dbHelper.getUser(email)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIdx = cursor.getColumnIndex(DatabaseHelper.KEY_NAME);
                int ageIdx = cursor.getColumnIndex(DatabaseHelper.KEY_AGE);
                int dobIdx = cursor.getColumnIndex(DatabaseHelper.KEY_DATE_OF_BIRTH);
                int bloodIdx = cursor.getColumnIndex(DatabaseHelper.KEY_BLOOD_GROUP);
                int cityIdx = cursor.getColumnIndex(DatabaseHelper.KEY_CITY);
                int condIdx = cursor.getColumnIndex(DatabaseHelper.KEY_DIAGNOSED_CONDITIONS);
                int notesIdx = cursor.getColumnIndex(DatabaseHelper.KEY_EMERGENCY_NOTES);
                int weightIdx = cursor.getColumnIndex(DatabaseHelper.KEY_WEIGHT);
                int heightIdx = cursor.getColumnIndex(DatabaseHelper.KEY_HEIGHT);

                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) setOptionalText(etName, cursor.getString(nameIdx));
                int ageVal = (ageIdx >= 0 && !cursor.isNull(ageIdx)) ? cursor.getInt(ageIdx) : 0;
                String dobVal = (dobIdx >= 0 && !cursor.isNull(dobIdx)) ? cursor.getString(dobIdx) : "";
                if (ageVal <= 0 && !dobVal.isEmpty()) {
                    ageVal = calculateAgeFromDob(dobVal);
                }
                if (etAge != null) {
                    if (ageVal > 0) etAge.setText(String.valueOf(ageVal));
                    else etAge.setText("");
                }
                if (dobIdx >= 0 && !cursor.isNull(dobIdx)) setOptionalText(etDob, cursor.getString(dobIdx));
                if (bloodIdx >= 0 && !cursor.isNull(bloodIdx)) setOptionalText(etBlood, cursor.getString(bloodIdx));
                if (cityIdx >= 0 && !cursor.isNull(cityIdx)) setOptionalText(etCity, cursor.getString(cityIdx));
                if (condIdx >= 0 && !cursor.isNull(condIdx)) setOptionalText(etConditions, cursor.getString(condIdx));
                if (notesIdx >= 0 && !cursor.isNull(notesIdx)) setOptionalText(etNotes, cursor.getString(notesIdx));
                if (weightIdx >= 0 && !cursor.isNull(weightIdx) && etWeight != null) {
                    double weightVal = cursor.getDouble(weightIdx);
                    if (weightVal > 0) etWeight.setText(String.valueOf(weightVal));
                }
                if (heightIdx >= 0 && !cursor.isNull(heightIdx) && etHeight != null) {
                    double heightVal = cursor.getDouble(heightIdx);
                    if (heightVal > 0) etHeight.setText(String.valueOf(heightVal));
                }
            }
        } catch (Exception ignored) {}
    }

    private void loadProfileRemote() {
        ApiClient.getRequest(requireContext(), ApiService.USER_PROFILE, new ApiClient.ApiCallback<String>() {
            @Override
            public void onSuccess(String result) {
                try {
                    JSONObject dto = new JSONObject(result);
                    String name = optionalValue(dto, "name", currentText(etName));
                    int age = dto.optInt("age", -1);
                    String phone = optionalValue(dto, "phoneNumber", currentText(etPhone));
                    String dob = optionalValue(dto, "dateOfBirth", currentText(etDob));
                    String blood = optionalValue(dto, "bloodGroup", currentText(etBlood));
                    String city = optionalValue(dto, "city", currentText(etCity));
                    String cond = optionalValue(dto, "diagnosedConditions", currentText(etConditions));
                    String notes = optionalValue(dto, "emergencyMedicalNotes", currentText(etNotes));
                    double weight = dto.optDouble("weightKg", -1);
                    double height = dto.optDouble("heightCm", -1);

                    if (age <= 0 && !dob.isEmpty()) {
                        age = calculateAgeFromDob(dob);
                    }

                    if (dto.has("name")) setOptionalText(etName, name);
                    if (dto.has("phoneNumber")) setOptionalText(etPhone, phone);
                    if (etAge != null) {
                        if (age > 0) etAge.setText(String.valueOf(age));
                        else etAge.setText("");
                    }
                    if (dto.has("dateOfBirth")) setOptionalText(etDob, dob);
                    if (dto.has("bloodGroup")) setOptionalText(etBlood, blood);
                    if (dto.has("city")) setOptionalText(etCity, city);
                    if (dto.has("diagnosedConditions")) setOptionalText(etConditions, cond);
                    if (dto.has("emergencyMedicalNotes")) setOptionalText(etNotes, notes);
                    String photo = dto.isNull("profilePhotoBase64") ? "" : dto.optString("profilePhotoBase64", "");
                    if (!photo.isEmpty()) {
                        byte[] bytes = Base64.decode(photo, Base64.DEFAULT);
                        String photoEmail = tokenManager.getUserEmail();
                        if (photoEmail != null && !photoEmail.isEmpty()) {
                            File avatar = new File(requireContext().getFilesDir(), "avatar_" + photoEmail.replaceAll("[^a-zA-Z0-9]", "_") + ".jpg");
                            try (FileOutputStream out = new FileOutputStream(avatar)) { out.write(bytes); }
                            appPreferences.saveProfileImagePath(photoEmail, avatar.getAbsolutePath());
                            displayAvatar();
                        }
                    } else {
                        String localEmail=tokenManager.getUserEmail();
                        String localPath=localEmail==null?null:appPreferences.getProfileImagePath(localEmail);
                        if(localPath!=null){File localAvatar=new File(localPath);if(localAvatar.isFile())syncProfilePhoto(localAvatar);}
                    }

                    String email = tokenManager.getUserEmail();
                    if (email != null && !email.isEmpty()) {
                        dbHelper.updateUserProfile(email, name, age, dob, blood, city, notes, weight, height, cond, null);
                    }
                } catch (Exception ignored) {}
            }

            @Override
            public void onError(String message) {}
        });
    }

    private String currentText(EditText field) {
        return field == null || field.getText() == null ? "" : cleanOptionalValue(field.getText().toString());
    }

    private String optionalValue(JSONObject source, String key, String fallback) {
        if (source == null || !source.has(key) || source.isNull(key)) return cleanOptionalValue(fallback);
        return cleanOptionalValue(source.optString(key, fallback));
    }

    private String cleanOptionalValue(String value) {
        if (value == null) return "";
        String clean = value.trim();
        return clean.isEmpty() || "null".equalsIgnoreCase(clean) ? "" : clean;
    }

    private void setOptionalText(EditText field, String value) {
        if (field != null) field.setText(cleanOptionalValue(value));
    }

    private void saveProfile() {
        String name = etName != null ? etName.getText().toString().trim() : "";
        String phone = etPhone != null ? etPhone.getText().toString().trim() : "";
        String dob = etDob != null ? etDob.getText().toString().trim() : "";
        String blood = etBlood != null ? etBlood.getText().toString().trim() : "";
        String city = etCity != null ? etCity.getText().toString().trim() : "";
        String cond = etConditions != null ? etConditions.getText().toString().trim() : "";
        String notes = etNotes != null ? etNotes.getText().toString().trim() : "";
        int age = -1;
        try { if (etAge != null) age = Integer.parseInt(etAge.getText().toString().trim()); } catch (Exception ignored) {}
        double weight = -1;
        try { if (etWeight != null) weight = Double.parseDouble(etWeight.getText().toString().trim()); } catch (Exception ignored) {}
        double height = -1;
        try { if (etHeight != null) height = Double.parseDouble(etHeight.getText().toString().trim()); } catch (Exception ignored) {}

        String email = tokenManager.getUserEmail();
        if (email != null && !email.isEmpty()) {
            dbHelper.updateUserProfile(email, name, age, dob, blood, city, notes, weight, height, cond, null);
        }

        try {
            JSONObject dto = new JSONObject();
            dto.put("name", name);
            dto.put("phoneNumber", phone);
            if (age > 0) dto.put("age", age);
            dto.put("dateOfBirth", dob);
            dto.put("bloodGroup", blood);
            dto.put("city", city);
            dto.put("diagnosedConditions", cond);
            dto.put("emergencyMedicalNotes", notes);
            if (weight > 0) dto.put("weightKg", weight);
            if (height > 0) dto.put("heightCm", height);

            ApiClient.putRequest(requireContext(), ApiService.USER_PROFILE, dto, new ApiClient.ApiCallback<String>() {
                @Override
                public void onSuccess(String result) {
                    Toast.makeText(requireContext(), "Health profile updated and synced!", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(requireContext(), "Offline Mode: Health profile saved locally", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Offline Mode: Health profile saved locally", Toast.LENGTH_SHORT).show();
        }
    }

    private int calculateAgeFromDob(String dobStr) {
        if (dobStr == null || dobStr.trim().isEmpty()) return -1;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date dob = sdf.parse(dobStr.trim());
            if (dob == null) return -1;
            Calendar dobCal = Calendar.getInstance();
            dobCal.setTime(dob);
            Calendar today = Calendar.getInstance();
            int age = today.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR);
            if (today.get(Calendar.DAY_OF_YEAR) < dobCal.get(Calendar.DAY_OF_YEAR)) {
                age--;
            }
            return age >= 0 ? age : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    private void syncProfilePhoto(File avatarFile) {
        try (FileInputStream in = new FileInputStream(avatarFile); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int n;
            while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
            JSONObject body = new JSONObject().put("profilePhotoBase64", Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP));
            ApiClient.putRequest(requireContext(), ApiService.USER_PROFILE, body, new ApiClient.ApiCallback<String>() {
                @Override public void onSuccess(String response) { }
                @Override public void onError(String message) { if (isAdded()) Toast.makeText(requireContext(), "Photo remains on this device; server sync failed", Toast.LENGTH_LONG).show(); }
            });
        } catch (Exception e) {
            if (isAdded()) Toast.makeText(requireContext(), "Profile photo could not be synced", Toast.LENGTH_SHORT).show();
        }
    }
}
