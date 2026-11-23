package com.example.mahila.ui.assistance;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mahila.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

public class HealthcareCenterAdapter extends RecyclerView.Adapter<HealthcareCenterAdapter.ViewHolder> {

    private final Context context;
    private final List<HealthcareCenter> centers = new ArrayList<>();

    public HealthcareCenterAdapter(Context context) {
        this.context = context;
    }

    public void updateCenters(List<HealthcareCenter> newCenters) {
        this.centers.clear();
        if (newCenters != null) {
            this.centers.addAll(newCenters);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_healthcare_center, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HealthcareCenter center = centers.get(position);
        holder.tvName.setText(center.getName());
        holder.chipCategory.setText(center.getCategory());
        holder.tvAddress.setText(center.getAddress());
        holder.tvPhone.setText(center.getPhone() != null && !center.getPhone().isEmpty() ? center.getPhone() : "Not Listed");

        holder.btnDirections.setOnClickListener(v -> openDirections(center));
        holder.btnCall.setOnClickListener(v -> dialPhone(center.getPhone()));
    }

    @Override
    public int getItemCount() {
        return centers.size();
    }

    private void openDirections(HealthcareCenter center) {
        String query = center.getName() + " " + center.getAddress();
        Uri uri = Uri.parse("geo:0,0?q=" + Uri.encode(query));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, uri);
        try {
            context.startActivity(mapIntent);
        } catch (ActivityNotFoundException e) {
            try {
                Intent webIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query)));
                context.startActivity(webIntent);
            } catch (Exception ex) {
                Toast.makeText(context, "No maps app or browser available", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void dialPhone(String phone) {
        if (phone == null || phone.trim().isEmpty() || phone.equalsIgnoreCase("Not Listed")) {
            Toast.makeText(context, "Phone number unavailable for this facility", Toast.LENGTH_SHORT).show();
            return;
        }
        String cleanNumber = phone.replaceAll("[^0-9+]", "");
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cleanNumber));
        try {
            context.startActivity(dialIntent);
        } catch (Exception e) {
            Toast.makeText(context, "Unable to launch phone dialer", Toast.LENGTH_SHORT).show();
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvAddress, tvPhone;
        Chip chipCategory;
        MaterialButton btnDirections, btnCall;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_center_name);
            chipCategory = itemView.findViewById(R.id.chip_center_category);
            tvAddress = itemView.findViewById(R.id.tv_center_address);
            tvPhone = itemView.findViewById(R.id.tv_center_phone);
            btnDirections = itemView.findViewById(R.id.btn_get_directions);
            btnCall = itemView.findViewById(R.id.btn_call_center);
        }
    }
}
