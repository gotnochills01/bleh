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

public class GovSchemeAdapter extends RecyclerView.Adapter<GovSchemeAdapter.ViewHolder> {

    private final Context context;
    private final List<GovScheme> schemeList;

    public GovSchemeAdapter(Context context, List<GovScheme> schemeList) {
        this.context = context;
        this.schemeList = schemeList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_gov_scheme, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        GovScheme scheme = schemeList.get(position);
        holder.tvTitle.setText(scheme.getTitle());
        holder.tvDescription.setText(scheme.getShortDescription());
        holder.tvEligibility.setText("• Eligibility: " + scheme.getEligibility());
        holder.tvBenefits.setText("• Benefits: " + scheme.getBenefits());

        holder.btnKnowMore.setOnClickListener(v -> openOfficialWebsite(scheme.getOfficialUrl()));
    }

    @Override
    public int getItemCount() {
        return schemeList != null ? schemeList.size() : 0;
    }

    private void openOfficialWebsite(String url) {
        if (url == null || url.isEmpty()) {
            Toast.makeText(context, "Official website URL unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            context.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(context, "Unable to open web browser", Toast.LENGTH_SHORT).show();
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvDescription, tvEligibility, tvBenefits;
        MaterialButton btnKnowMore;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_scheme_title);
            tvDescription = itemView.findViewById(R.id.tv_scheme_description);
            tvEligibility = itemView.findViewById(R.id.tv_scheme_eligibility);
            tvBenefits = itemView.findViewById(R.id.tv_scheme_benefits);
            btnKnowMore = itemView.findViewById(R.id.btn_know_more);
        }
    }
}
