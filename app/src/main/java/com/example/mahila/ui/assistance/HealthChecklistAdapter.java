package com.example.mahila.ui.assistance;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mahila.R;

import java.util.ArrayList;
import java.util.List;

public class HealthChecklistAdapter extends RecyclerView.Adapter<HealthChecklistAdapter.ViewHolder> {

    public interface OnChecklistChangeListener {
        void onItemCheckedChanged(ChecklistItem item, boolean isChecked);
    }

    private final Context context;
    private final List<ChecklistItem> items = new ArrayList<>();
    private final OnChecklistChangeListener listener;

    public HealthChecklistAdapter(Context context, OnChecklistChangeListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<ChecklistItem> newItems) {
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_health_checklist, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChecklistItem item = items.get(position);
        holder.tvEmoji.setText(item.getIconEmoji());
        holder.tvTitle.setText(item.getTitle());
        holder.tvSubtitle.setText(item.getSubtitle());

        holder.cbCompleted.setOnCheckedChangeListener(null);
        holder.cbCompleted.setChecked(item.isCompleted());

        updateStrikethrough(holder.tvTitle, item.isCompleted());

        holder.cbCompleted.setOnCheckedChangeListener((buttonView, isChecked) -> {
            item.setCompleted(isChecked);
            updateStrikethrough(holder.tvTitle, isChecked);
            if (listener != null) {
                listener.onItemCheckedChanged(item, isChecked);
            }
        });

        holder.itemView.setOnClickListener(v -> holder.cbCompleted.toggle());
    }

    private void updateStrikethrough(TextView textView, boolean isChecked) {
        if (isChecked) {
            textView.setPaintFlags(textView.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            textView.setPaintFlags(textView.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvEmoji, tvTitle, tvSubtitle;
        CheckBox cbCompleted;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvEmoji = itemView.findViewById(R.id.tv_item_emoji);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvSubtitle = itemView.findViewById(R.id.tv_item_subtitle);
            cbCompleted = itemView.findViewById(R.id.cb_item_completed);
        }
    }
}
