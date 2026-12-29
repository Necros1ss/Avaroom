package com.avaroom.app.data.remote;

import android.content.Context;

import androidx.annotation.NonNull;

import com.bumptech.glide.Glide;
import com.bumptech.glide.Registry;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.module.AppGlideModule;

import java.io.InputStream;

/**
 * Routes Glide HTTP requests through RetrofitClient's shared OkHttpClient so protected
 * /api/chat/media/ images automatically refresh expired Bearer tokens via OkHttp Authenticator.
 */
@GlideModule
public final class AvaroomGlideModule extends AppGlideModule {
    @Override
    public void registerComponents(@NonNull Context context, @NonNull Glide glide, @NonNull Registry registry) {
        RetrofitClient.init(context);
        registry.replace(
                GlideUrl.class,
                InputStream.class,
                new OkHttpUrlLoader.Factory(RetrofitClient.getHttpClient())
        );
    }

    @Override
    public boolean isManifestParsingEnabled() {
        return false;
    }
}
