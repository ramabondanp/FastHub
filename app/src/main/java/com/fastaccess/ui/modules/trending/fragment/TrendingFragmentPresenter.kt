package com.fastaccess.ui.modules.trending.fragment

import android.view.View
import com.fastaccess.data.dao.TrendingModel
import com.fastaccess.helper.RxHelper
import com.fastaccess.provider.rest.jsoup.JsoupProvider
import com.fastaccess.provider.rest.jsoup.TrendingParser
import com.fastaccess.ui.base.mvp.presenter.BasePresenter
import com.fastaccess.ui.modules.repos.RepoPagerActivity
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import java.util.*
import kotlin.collections.ArrayList

/**
 * Created by Kosh on 30 May 2017, 11:04 PM
 */

class TrendingFragmentPresenter : BasePresenter<TrendingFragmentMvp.View>(), TrendingFragmentMvp.Presenter {

    private var disposel: Disposable? = null

    private val trendingList: ArrayList<TrendingModel> = ArrayList()

    override fun getTendingList(): ArrayList<TrendingModel> {
        return trendingList
    }

    override fun onItemLongClick(position: Int, v: View?, item: TrendingModel?) {}

    override fun onItemClick(position: Int, v: View?, item: TrendingModel?) {
        val split = item?.title?.trim()?.split("/") ?: return
        v?.context?.let { it.startActivity(RepoPagerActivity.createIntent(it, split[1].trim(), split[0].trim())) }
    }

    override fun onCallApi(lang: String, since: String) {
        disposel?.let { if (!it.isDisposed) it.dispose() }

        val language = if (lang == "All") "" else lang.replace(" ", "-").toLowerCase(Locale.getDefault())

        disposel = RxHelper.getObservable(JsoupProvider.getTrendingService("https://github.com/trending/").getTrending(language, since))
            .doOnSubscribe {
                sendToView {
                    it.showProgress(0)
                    it.clearAdapter()
                }
            }.flatMap {
                RxHelper.getObservable(Observable.fromCallable { TrendingParser.parse(it.body() ?: "") })
            }.subscribe(
                { response -> sendToView { view -> view.onNotifyAdapter(response) } },
                { throwable -> onError(throwable) },
                { sendToView { it.hideProgress() } }
            )
        manageDisposable(disposel)
    }
}
