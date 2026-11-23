package com.example.mahila.ui.assistance;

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

import java.util.List;

public class AssistanceHelplineAdapter extends RecyclerView.Adapter<AssistanceHelplineAdapter.ViewHolder> {

    private final Context context;
    private final List<AssistanceHelpline> helplineList;

    public AssistanceHelplineAdapter(Context context, List<AssistanceHelpline> helplineList) {
        this.context = context;
        this.helplineList = helplineList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_assistance_helpline, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AssistanceHelpline item = helplineList.get(position);
        holder.tvTitle.setText(item.getTitle());
        holder.tvNumber.setText(item.getNumber());
        holder.tvDescription.setText(item.getDescription());
        holder.tvNote.setText(item.getAvailabilityNote());

        holder.btnCall.setOnClickListener(v -> dialHelpline(item.getNumber()));
    }

    @Override
    public int getItemCount() {
        return helplineList != null ? helplineList.size() : 0;
    }

    private void dialHelpline(String number) {
        if (number == null || number.trim().isEmpty()) {
            Toast.makeText(context, "Helpline number unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        String cleanNumber = number.replaceAll("[^0-9]", "");
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cleanNumber));
        try {
            context.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(context, "Unable to launch dialer", Toast.LENGTH_SHORT).show();
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvNumber, tvDescription, tvNote;
        MaterialButton btnCall;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_helpline_title);
            tvNumber = itemView.findViewById(R.id.tv_helpline_number);
            tvDescription = itemView.findViewById(R.id.tv_helpline_description);
            tvNote = itemView.findViewById(R.id.tv_helpline_note);
            btnCall = itemView.findViewById(R.id.btn_call_helpline);
        }
    }
}
