package com.mrikso.kodikdownloader.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.ListSearchHistoryItemBinding;
import com.mrikso.kodikdownloader.db.SearchHistoryEntity;

import java.util.ArrayList;
import java.util.List;

public class SearchHistoryAdapter
        extends RecyclerView.Adapter<SearchHistoryAdapter.ViewHolder> {

    public interface OnSearchHistoryListener {
        void onHistoryItemClicked(SearchHistoryEntity item);
        void onHistoryItemDeleted(SearchHistoryEntity item);
    }

    private List<SearchHistoryEntity> items = new ArrayList<>();
    private OnSearchHistoryListener listener;

    public void setItems(List<SearchHistoryEntity> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setListener(OnSearchHistoryListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListSearchHistoryItemBinding binding =
                ListSearchHistoryItemBinding.inflate(inflater, parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    protected class ViewHolder extends RecyclerView.ViewHolder {
        private final ListSearchHistoryItemBinding binding;

        public ViewHolder(@NonNull ListSearchHistoryItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(SearchHistoryEntity item) {
            binding.queryText.setText(item.query);

            String[] methods =
                    binding.getRoot().getResources().getStringArray(R.array.methods_array);
            if (item.mode > 0 && item.mode < methods.length) {
                binding.modeText.setVisibility(View.VISIBLE);
                binding.modeText.setText(methods[item.mode]);
            } else {
                binding.modeText.setVisibility(View.GONE);
            }

            if (listener != null) {
                binding.getRoot().setOnClickListener(v -> listener.onHistoryItemClicked(item));
                binding.deleteBtn.setOnClickListener(v -> listener.onHistoryItemDeleted(item));
            }
        }
    }
}
