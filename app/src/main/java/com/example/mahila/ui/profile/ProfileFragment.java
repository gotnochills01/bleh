package com.example.mahila.ui.profile;

import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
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
import androidx.fragment.app.Fragment;

import com.example.mahila.AppPreferences;
import com.example.mahila.DatabaseHelper;
import com.example.mahila.R;
import com.example.mahila.api.ApiClient;
import com.example.mahila.api.ApiService;
import com.example.mahila.api.TokenManager;
import com.example.mahila.utils.ProfileFieldValues;
import com.example.mahila.utils.ProfileAvatar;
import com.google.android.material.imageview.ShapeableImageView;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class ProfileFragment extends Fragment {

    private EditText etName, etAge, etDob, etWeight, etHeight, etBlood, etCity, etConditions, etNotes;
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
        etAge        = root.findViewById(R.id.et_profile_age);
        etDob        = root.findViewById(R.id.et_profile_dob);
        etWeight     = root.findViewById(R.id.et_profile_weight);
        etHeight     = root.findViewById(R.id.et_profile_height);
        etBlood      = root.findViewById(R.id.et_profile_blood);
        etCity       = root.findViewById(R.id.et_profile_city);
        etConditions = root.findViewById(R.id.et_profile_conditions);
        etNotes      = root.findViewById(R.id.et_profile_notes);

        if (etName != null) etName.setText(ProfileFieldValues.forDisplay(tokenManager.getUserName()));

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
            Toast.makeText(requireContext(), "Sign in before changing your profile picture", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream inputStream = requireContext().getContentResolver().openInputStream(uri)) {
                if (inputStream == null) throw new IllegalStateException("Image could not be opened");
                BitmapFactory.decodeStream(inputStream, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IllegalArgumentException("Invalid image");
            BitmapFactory.Options options = new BitmapFactory.Options();
            while (bounds.outWidth / options.inSampleSize > 512 || bounds.outHeight / options.inSampleSize > 512) {
                options.inSampleSize *= 2;
            }
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bitmap;
            try (InputStream inputStream = requireContext().getContentResolver().openInputStream(uri)) {
                if (inputStream == null) throw new IllegalStateException("Image could not be opened");
                bitmap = BitmapFactory.decodeStream(inputStream, null, options);
            }

            if (bitmap != null) {
                String safeFilename = "avatar_" + Integer.toHexString(email.toLowerCase(java.util.Locale.ROOT).hashCode())
                        + "_" + System.currentTimeMillis() + ".jpg";
                File avatarFile = new File(requireContext().getFilesDir(), safeFilename);

                try (FileOutputStream fos = new FileOutputStream(avatarFile)) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)) {
                        throw new IllegalStateException("Image could not be saved");
                    }
                    fos.flush();
                } finally {
                    bitmap.recycle();
                }

                appPreferences.saveProfileImagePath(email, avatarFile.getAbsolutePath());
                Toast.makeText(requireContext(), "Profile picture updated!", Toast.LENGTH_SHORT).show();
                displayAvatar();
            } else {
                Toast.makeText(requireContext(), "This image could not be read", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Failed to save profile picture", Toast.LENGTH_SHORT).show();
        }
    }

    private void displayAvatar() {
        if (imgAvatar == null) return;

        String email = tokenManager.getUserEmail();
        if (email == null) email = "";

        ProfileAvatar.bind(requireContext(), imgAvatar, appPreferences, email, 14);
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

                if (etName != null) etName.setText(ProfileFieldValues.merge(
                        nameIdx >= 0 && !cursor.isNull(nameIdx) ? cursor.getString(nameIdx) : null, currentValue(etName)));
                if (ageIdx >= 0 && !cursor.isNull(ageIdx) && etAge != null) {
                    int ageVal = cursor.getInt(ageIdx);
                    if (ageVal > 0) etAge.setText(String.valueOf(ageVal));
                }
                if (etDob != null) etDob.setText(ProfileFieldValues.forDisplay(dobIdx >= 0 && !cursor.isNull(dobIdx) ? cursor.getString(dobIdx) : null));
                if (etBlood != null) etBlood.setText(ProfileFieldValues.forDisplay(bloodIdx >= 0 && !cursor.isNull(bloodIdx) ? cursor.getString(bloodIdx) : null));
                if (etCity != null) etCity.setText(ProfileFieldValues.forDisplay(cityIdx >= 0 && !cursor.isNull(cityIdx) ? cursor.getString(cityIdx) : null));
                if (etConditions != null) etConditions.setText(ProfileFieldValues.forDisplay(condIdx >= 0 && !cursor.isNull(condIdx) ? cursor.getString(condIdx) : null));
                if (etNotes != null) etNotes.setText(ProfileFieldValues.forDisplay(notesIdx >= 0 && !cursor.isNull(notesIdx) ? cursor.getString(notesIdx) : null));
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
                    String name = ProfileFieldValues.merge(dto.optString("name", null), currentValue(etName));
                    int age = dto.optInt("age", -1);
                    String dob = ProfileFieldValues.merge(dto.optString("dateOfBirth", null), currentValue(etDob));
                    String blood = ProfileFieldValues.merge(dto.optString("bloodGroup", null), currentValue(etBlood));
                    String city = ProfileFieldValues.merge(dto.optString("city", null), currentValue(etCity));
                    String cond = ProfileFieldValues.merge(dto.optString("diagnosedConditions", null), currentValue(etConditions));
                    String notes = ProfileFieldValues.merge(dto.optString("emergencyMedicalNotes", null), currentValue(etNotes));
                    double weight = dto.optDouble("weightKg", dto.optDouble("weight", -1));
                    double height = dto.optDouble("heightCm", dto.optDouble("height", -1));

                    if (!name.isEmpty() && etName != null) etName.setText(name);
                    if (age > 0 && etAge != null) etAge.setText(String.valueOf(age));
                    if (!dob.isEmpty() && etDob != null) etDob.setText(dob);
                    if (!blood.isEmpty() && etBlood != null) etBlood.setText(blood);
                    if (!city.isEmpty() && etCity != null) etCity.setText(city);
                    if (!cond.isEmpty() && etConditions != null) etConditions.setText(cond);
                    if (!notes.isEmpty() && etNotes != null) etNotes.setText(notes);

                    String email = tokenManager.getUserEmail();
                    if (email != null && !email.isEmpty()) {
                        dbHelper.updateUserProfile(email, ProfileFieldValues.forUpdate(name), age,
                                ProfileFieldValues.forUpdate(dob), ProfileFieldValues.forUpdate(blood),
                                ProfileFieldValues.forUpdate(city), ProfileFieldValues.forUpdate(notes),
                                weight, height, ProfileFieldValues.forUpdate(cond), null);
                    }
                } catch (Exception ignored) {}
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void saveProfile() {
        String name = currentValue(etName);
        String dob = currentValue(etDob);
        String blood = currentValue(etBlood);
        String city = currentValue(etCity);
        String cond = currentValue(etConditions);
        String notes = currentValue(etNotes);
        int age = -1;
        try { if (etAge != null) age = Integer.parseInt(etAge.getText().toString().trim()); } catch (Exception ignored) {}
        double weight = -1;
        try { if (etWeight != null) weight = Double.parseDouble(etWeight.getText().toString().trim()); } catch (Exception ignored) {}
        double height = -1;
        try { if (etHeight != null) height = Double.parseDouble(etHeight.getText().toString().trim()); } catch (Exception ignored) {}

        String email = tokenManager.getUserEmail();
        if (email != null && !email.isEmpty()) {
            dbHelper.updateUserProfile(email, ProfileFieldValues.forUpdate(name), age,
                    ProfileFieldValues.forUpdate(dob), ProfileFieldValues.forUpdate(blood),
                    ProfileFieldValues.forUpdate(city), ProfileFieldValues.forUpdate(notes),
                    weight, height, ProfileFieldValues.forUpdate(cond), null);
        }

        try {
            JSONObject dto = new JSONObject();
            if (ProfileFieldValues.forUpdate(name) != null) dto.put("name", name);
            if (age > 0) dto.put("age", age);
            if (ProfileFieldValues.forUpdate(dob) != null) dto.put("dateOfBirth", dob);
            if (ProfileFieldValues.forUpdate(blood) != null) dto.put("bloodGroup", blood);
            if (ProfileFieldValues.forUpdate(city) != null) dto.put("city", city);
            if (ProfileFieldValues.forUpdate(notes) != null) dto.put("emergencyMedicalNotes", notes);
            if (ProfileFieldValues.forUpdate(cond) != null) dto.put("diagnosedConditions", cond);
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

    private String currentValue(EditText field) {
        return field == null ? "" : ProfileFieldValues.forDisplay(field.getText() == null ? null : field.getText().toString());
    }
}
