package com.fastaccess.provider.rest;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fastaccess.BuildConfig;
import com.fastaccess.data.service.LoginRestService;
import com.fastaccess.helper.InputHelper;
import com.fastaccess.provider.rest.converters.GithubResponseConverter;
import com.fastaccess.provider.rest.interceptors.AuthenticationInterceptor;
import com.fastaccess.provider.scheme.LinkParserHelper;
import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.lang.reflect.Modifier;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.adapter.rxjava2.RxJava2CallAdapterFactory;

/**
 * Created by Kosh on 08 Feb 2017, 8:37 PM
 */

public class LoginProvider {

    private final static Gson gson = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .excludeFieldsWithModifiers(Modifier.FINAL, Modifier.TRANSIENT, Modifier.STATIC)
            .setDateFormat("yyyy-MM-dd HH:mm:ss")
            .setPrettyPrinting()
            .create();

    private static OkHttpClient provideOkHttpClient(@Nullable String authToken) {
        OkHttpClient.Builder client = new OkHttpClient.Builder();
        if (BuildConfig.DEBUG) {
            // No bodies or headers here, they carry the client secret and the access token.
            client.addInterceptor(new HttpLoggingInterceptor()
                    .setLevel(HttpLoggingInterceptor.Level.BASIC));
        }
        if (authToken != null) {
            client.addInterceptor(new AuthenticationInterceptor(authToken));
        }
        return client.build();
    }

    private static LoginRestService provideService(@NonNull String baseUrl, @Nullable String authToken) {
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(provideOkHttpClient(authToken))
                .addConverterFactory(new GithubResponseConverter(gson))
                .addCallAdapterFactory(RxJava2CallAdapterFactory.create())
                .build()
                .create(LoginRestService.class);
    }

    /**
     * Exchanges an OAuth code. Sends no Authorization header, so the account in use is not involved.
     */
    @NonNull public static LoginRestService getOAuthRestService() {
        return provideService("https://github.com/login/oauth/", null);
    }

    @NonNull public static LoginRestService getLoginRestService(@NonNull String authToken, @Nullable String enterpriseUrl) {
        return provideService(InputHelper.isEmpty(enterpriseUrl) ? BuildConfig.REST_URL
                                                                 : LinkParserHelper.getEndpoint(enterpriseUrl), authToken);
    }
}
