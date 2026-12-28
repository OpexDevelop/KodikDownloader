package com.mrikso.kodikdownloader.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.ListBookmarkItemBinding;
import com.mrikso.kodikdownloader.db.BookmarkEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BookmarksAdapter extends RecyclerView.Adapter<BookmarksAdapter.ViewHolder> {

    public interface OnBookmarkListener {
        void onBookmarkClicked(BookmarkEntity item);
        void onBookmarkMenuClicked(BookmarkEntity item);
    }

    private List<BookmarkEntity> items = new ArrayList<>();
    private OnBookmarkListener listener;

    public void setItems(List<BookmarkEntity> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setListener(OnBookmarkListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListBookmarkItemBinding binding =
                ListBookmarkItemBinding.inflate(inflater, parent, false);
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
        private final ListBookmarkItemBinding binding;

        public ViewHolder(@NonNull ListBookmarkItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(BookmarkEntity item) {
            Context context = binding.getRoot().getContext();

            if (!TextUtils.isEmpty(item.posterUrl)) {
                Glide.with(binding.poster)
                        .load(item.posterUrl)
                        .placeholder(R.drawable.bg_poster_placeholder)
                        .error(R.drawable.bg_poster_placeholder)
                        .centerCrop()
                        .into(binding.poster);
            } else {
                Glide.with(binding.poster).clear(binding.poster);
                binding.poster.setImageResource(R.drawable.bg_poster_placeholder);
            }

            binding.titleName.setText(item.title);

            String orig =
                    item.year > 0
                            ? (!TextUtils.isEmpty(item.titleOrig)
                                    ? item.year + " / " + item.titleOrig
                                    : String.valueOf(item.year))
                            : item.titleOrig;
            if (TextUtils.isEmpty(orig)) {
                binding.titleNameOrig.setVisibility(View.GONE);
            } else {
                binding.titleNameOrig.setVisibility(View.VISIBLE);
                binding.titleNameOrig.setText(orig);
            }

            List<String> meta = new ArrayList<>();
            boolean isSerial = item.type != null && item.type.contains("serial");
            if (isSerial && item.episodesCount > 0) {
                meta.add(
                        context.getResources()
                                .getQuantityString(
                                        R.plurals.episode_hint,
                                        item.episodesCount,
                                        item.episodesCount));
            }
            if (!TextUtils.isEmpty(item.preferredTranslationTitle)) {
                meta.add(item.preferredTranslationTitle);
            }
            if (item.shikimoriRating != null && item.shikimoriRating > 0) {
                meta.add(
                        context.getString(
                                R.string.rating_shiki,
                                String.format(Locale.US, "%.1f", item.shikimoriRating)));
            } else if (item.kinopoiskRating != null && item.kinopoiskRating > 0) {
                meta.add(
                        context.getString(
                                R.string.rating_kp,
                                String.format(Locale.US, "%.1f", item.kinopoiskRating)));
            }

            if (meta.isEmpty()) {
                binding.titleMeta.setVisibility(View.GONE);
            } else {
                binding.titleMeta.setVisibility(View.VISIBLE);
                binding.titleMeta.setText(TextUtils.join(" • ", meta));
            }

            if (listener != null) {
                binding.getRoot().setOnClickListener(v -> listener.onBookmarkClicked(item));
                binding.getRoot()
                        .setOnLongClickListener(
                                v -> {
                                    listener.onBookmarkMenuClicked(item);
                                    return true;
                                });
                binding.moreBtn.setOnClickListener(v -> listener.onBookmarkMenuClicked(item));
            }
        }
    }
}
