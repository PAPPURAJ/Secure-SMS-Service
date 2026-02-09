package com.rajbtc.securesmsservice.conversation;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.rajbtc.securesmsservice.R;

import java.util.List;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private List<ConversationItem> items;
    private final OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(String number);
    }

    public HistoryAdapter(List<ConversationItem> items, OnItemClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_conversation_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ConversationItem item = items.get(position);
        holder.tvNumber.setText(item.getNumber());
        holder.tvLastMsg.setText(item.getLastMessage());

        long diff = System.currentTimeMillis() - item.getTimestamp();
        String timeStr;
        if (diff < 60000)
            timeStr = "Just now";
        else if (diff < 3600000)
            timeStr = (diff / 60000) + "m ago";
        else if (diff < 86400000)
            timeStr = (diff / 3600000) + "h ago";
        else
            timeStr = (diff / 86400000) + "d ago";

        if (item.getTimestamp() == 0)
            timeStr = "";

        holder.tvTimestamp.setText(timeStr);

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item.getNumber()));
    }

    public void updateItems(List<ConversationItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvNumber, tvLastMsg, tvTimestamp;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNumber = itemView.findViewById(R.id.tvNumber);
            tvLastMsg = itemView.findViewById(R.id.tvLastMessage);
            tvTimestamp = itemView.findViewById(R.id.tvTimestamp);
        }
    }
}
