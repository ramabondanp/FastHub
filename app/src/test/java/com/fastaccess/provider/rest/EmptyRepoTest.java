package com.fastaccess.provider.rest;

import com.fastaccess.data.dao.Pageable;
import com.fastaccess.data.dao.model.Commit;
import com.fastaccess.data.dao.model.User;
import com.fastaccess.data.service.RepoService;
import com.fastaccess.provider.rest.converters.GithubResponseConverter;
import com.fastaccess.provider.rest.interceptors.PaginationInterceptor;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import io.reactivex.observers.TestObserver;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import retrofit2.HttpException;
import retrofit2.Retrofit;
import retrofit2.adapter.rxjava2.RxJava2CallAdapterFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EmptyRepoTest {

    @Test public void noContributors() {
        assertNull(contributors(204, "").assertNoErrors().values().get(0).getItems());
    }

    @Test public void noCommits() {
        TestObserver<Pageable<Commit>> commits = RestProvider.emptyOnCode(
                service(409, "{\"message\":\"Git Repository is empty.\"}").getCommits("a", "b", "main", 1), 409).test();
        assertNull(commits.assertNoErrors().values().get(0).getItems());
    }

    @Test public void keepsItems() {
        Pageable<User> contributors = contributors(200, "[{\"login\":\"octocat\"}]").assertNoErrors().values().get(0);
        assertEquals("octocat", contributors.getItems().get(0).getLogin());
    }

    @Test public void keepsOtherErrors() {
        TestObserver<Pageable<User>> contributors = contributors(403, "{\"message\":\"Too large\"}");
        contributors.assertError(HttpException.class);
        assertEquals("Too large", RestProvider.getErrorResponse(contributors.errors().get(0)).getMessage());
    }

    private static TestObserver<Pageable<User>> contributors(int code, String body) {
        return RestProvider.emptyOnCode(service(code, body).getContributors("a", "b", 1), 204).test();
    }

    private static RepoService service(int code, String body) {
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new PaginationInterceptor())
                .addInterceptor(chain -> new Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(code)
                        .message("")
                        .body(ResponseBody.create(MediaType.parse("application/json"), body))
                        .build())
                .build();
        return new Retrofit.Builder()
                .baseUrl("https://api.github.com/")
                .client(client)
                .addConverterFactory(new GithubResponseConverter(RestProvider.gson))
                .addCallAdapterFactory(RxJava2CallAdapterFactory.create())
                .build()
                .create(RepoService.class);
    }
}
