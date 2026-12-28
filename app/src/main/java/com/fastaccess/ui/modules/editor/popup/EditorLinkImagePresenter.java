package com.fastaccess.ui.modules.editor.popup;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fastaccess.App;
import com.fastaccess.data.dao.ImgurReponseModel;
import com.fastaccess.helper.FileHelper;
import com.fastaccess.provider.rest.ImgurProvider;
import com.fastaccess.ui.base.mvp.presenter.BasePresenter;

import io.reactivex.Observable;
import okhttp3.MediaType;
import okhttp3.RequestBody;

/**
 * Created by Kosh on 15 Apr 2017, 9:08 PM
 */

public class EditorLinkImagePresenter extends BasePresenter<EditorLinkImageMvp.View> implements EditorLinkImageMvp.Presenter {
    @Override public void onSubmit(@Nullable String title, @NonNull Uri uri) {
        makeRestCall(Observable.fromCallable(() -> FileHelper.copyToCache(App.getInstance(), uri))
                        .flatMap(file -> ImgurProvider.getImgurService()
                                .postImage(title, RequestBody.create(MediaType.parse("image/*"), file))
                                .doFinally(file::delete)),
                imgurReponseModel -> {
                    if (imgurReponseModel.getData() != null) {
                        ImgurReponseModel.ImgurImage imageResponse = imgurReponseModel.getData();
                        sendToView(view -> view.onUploaded(title == null ? imageResponse.getTitle() : title, imageResponse.getLink()));
                        return;
                    }
                    sendToView(view -> view.onUploaded(null, null));
                }, false);
    }
}
