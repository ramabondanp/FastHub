package com.fastaccess.ui.modules.login;

import android.content.Intent;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fastaccess.R;
import com.fastaccess.data.dao.AccessTokenModel;
import com.fastaccess.data.dao.model.Login;
import com.fastaccess.helper.GithubConfigHelper;
import com.fastaccess.helper.InputHelper;
import com.fastaccess.helper.OAuthHelper;
import com.fastaccess.helper.PrefGetter;
import com.fastaccess.provider.rest.LoginProvider;
import com.fastaccess.provider.rest.RestProvider;
import com.fastaccess.ui.base.mvp.presenter.BasePresenter;

/**
 * Created by Kosh on 09 Nov 2016, 9:43 PM
 */

public class LoginPresenter extends BasePresenter<LoginMvp.View> implements LoginMvp.Presenter {

    LoginPresenter() {
        RestProvider.clearHttpClient();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
    }

    @Override public void onError(@NonNull Throwable throwable) {
        if (RestProvider.getErrorCode(throwable) == 401) {
            sendToView(view -> view.showMessage(R.string.error, R.string.failed_login));
            return;
        }
        sendToView(view -> view.showErrorMessage(throwable.getMessage()));
    }

    @Override public void onTokenResponse(@Nullable AccessTokenModel modelResponse) {
        if (modelResponse != null) {
            if (!InputHelper.isEmpty(modelResponse.getAccessToken())) {
                loginWithToken(modelResponse.getAccessToken(), null);
                return;
            }
            // GitHub reports a rejected code or wrong client credentials with HTTP 200 and an error body.
            if (!InputHelper.isEmpty(modelResponse.getErrorDescription())) {
                sendToView(view -> view.showErrorMessage(modelResponse.getErrorDescription()));
                return;
            }
        }
        sendToView(view -> view.showMessage(R.string.error, R.string.failed_login));
    }

    @NonNull @Override public Uri getAuthorizationUrl() {
        String state = OAuthHelper.randomToken();
        String codeVerifier = OAuthHelper.randomToken();
        PrefGetter.setOAuthRequest(state, codeVerifier);
        return new Uri.Builder().scheme("https")
                .authority("github.com")
                .appendPath("login")
                .appendPath("oauth")
                .appendPath("authorize")
                .appendQueryParameter("client_id", GithubConfigHelper.getClientId())
                .appendQueryParameter("redirect_uri", GithubConfigHelper.getRedirectUrl())
                .appendQueryParameter("scope", "user,repo,gist,notifications,read:org")
                .appendQueryParameter("state", state)
                .appendQueryParameter("code_challenge", OAuthHelper.codeChallenge(codeVerifier))
                .appendQueryParameter("code_challenge_method", "S256")
                .build();
    }

    @Override public void onHandleAuthIntent(@Nullable Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri uri = intent.getData();
        if (!uri.toString().startsWith(GithubConfigHelper.getRedirectUrl())) return;
        String state = PrefGetter.getOAuthState();
        String codeVerifier = PrefGetter.getOAuthCodeVerifier();
        if (InputHelper.isEmpty(state) || InputHelper.isEmpty(codeVerifier) || !state.equals(uri.getQueryParameter("state"))) {
            // Not the answer to a login this app started.
            sendToView(view -> view.showMessage(R.string.error, R.string.failed_login));
            return;
        }
        PrefGetter.setOAuthRequest(null, null);
        String code = uri.getQueryParameter("code");
        if (InputHelper.isEmpty(code)) {
            String description = uri.getQueryParameter("error_description");
            if (InputHelper.isEmpty(description)) {
                sendToView(view -> view.showMessage(R.string.error, R.string.failed_login));
            } else {
                sendToView(view -> view.showErrorMessage(description));
            }
            return;
        }
        makeRestCall(LoginProvider.getOAuthRestService().getAccessToken(code, GithubConfigHelper.getClientId(),
                GithubConfigHelper.getSecret(), GithubConfigHelper.getRedirectUrl(), codeVerifier), this::onTokenResponse);
    }

    @Override public void onUserResponse(@Nullable Login userModel) {
        if (userModel != null) {
            manageObservable(Login.onMultipleLogin(userModel, isEnterprise(), true)
                    .doOnComplete(() -> sendToView(view -> view.onSuccessfullyLoggedIn(isEnterprise()))));
            return;
        }
        sendToView(view -> view.showMessage(R.string.error, R.string.failed_login));
    }

    @Override public void login(@NonNull String token, @Nullable String endpoint) {
        if (getView() == null) return;
        String trimmedToken = token.trim();
        boolean tokenIsEmpty = InputHelper.isEmpty(trimmedToken);
        boolean endpointIsEmpty = InputHelper.isEmpty(endpoint) && isEnterprise();
        getView().onEmptyToken(tokenIsEmpty);
        getView().onEmptyEndpoint(endpointIsEmpty);
        if (tokenIsEmpty || endpointIsEmpty) return;
        try {
            loginWithToken(trimmedToken, isEnterprise() ? endpoint.trim() : null);
        } catch (IllegalArgumentException e) { // malformed endpoint url or token
            sendToView(view -> view.showErrorMessage(e.getMessage()));
        }
    }

    /**
     * The token is only stored once GitHub accepted it, a failed attempt must not break the account in use.
     */
    private void loginWithToken(@NonNull String token, @Nullable String endpoint) {
        makeRestCall(LoginProvider.getLoginRestService(token, endpoint).getUser(), login -> {
            if (isEnterprise()) {
                PrefGetter.setEnterpriseOtpCode(null);
                PrefGetter.setTokenEnterprise(token);
                PrefGetter.setEnterpriseUrl(endpoint);
            } else {
                PrefGetter.setOtpCode(null);
                PrefGetter.setToken(token);
            }
            onUserResponse(login);
        });
    }
}
