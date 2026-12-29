package com.mrikso.kodikdownloader.dialogs;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.mrikso.kodikdownloader.databinding.DialogPosterBinding;

public class PosterDialogFragment extends DialogFragment {

    public static final String TAG = "PosterDialogFragment";
    private static final String ARG_URL = "arg_url";
    private static final String ARG_TITLE = "arg_title";

    private DialogPosterBinding binding;

    public static PosterDialogFragment newInstance(String url, String title) {
        Bundle args = new Bundle();
        args.putString(ARG_URL, url);
        args.putString(ARG_TITLE, title);
        PosterDialogFragment fragment = new PosterDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(DialogFragment.STYLE_NO_FRAME, 0);
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = DialogPosterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        String url = args != null ? args.getString(ARG_URL) : null;
        String title = args != null ? args.getString(ARG_TITLE) : null;

        if (TextUtils.isEmpty(url)) {
            dismiss();
            return;
        }
        if (!TextUtils.isEmpty(title)) {
            binding.posterImage.setContentDescription(title);
        }

        View.OnClickListener closeClick = v -> dismiss();
        binding.root.setOnClickListener(closeClick);
        binding.posterImage.setOnClickListener(closeClick);
        binding.closeBtn.setOnClickListener(closeClick);

        Glide.with(this)
                .load(url)
                .fitCenter()
                .listener(
                        new RequestListener<Drawable>() {
                            @Override
                            public boolean onLoadFailed(
                                    @Nullable GlideException e,
                                    Object model,
                                    Target<Drawable> target,
                                    boolean isFirstResource) {
                                if (binding != null) {
                                    binding.progressBar.setVisibility(View.GONE);
                                }
                                return false;
                            }

                            @Override
                            public boolean onResourceReady(
                                    Drawable resource,
                                    Object model,
                                    Target<Drawable> target,
                                    DataSource dataSource,
                                    boolean isFirstResource) {
                                if (binding != null) {
                                    binding.progressBar.setVisibility(View.GONE);
                                }
                                return false;
                            }
                        })
                .into(binding.posterImage);
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            Window window = dialog.getWindow();
            window.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new ColorDrawable(0xE6000000));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
