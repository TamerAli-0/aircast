package com.aircast.iptv;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import okhttp3.OkHttpClient;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class M3UFetcher_Factory implements Factory<M3UFetcher> {
  private final Provider<OkHttpClient> okHttpClientProvider;

  private final Provider<Context> contextProvider;

  public M3UFetcher_Factory(Provider<OkHttpClient> okHttpClientProvider,
      Provider<Context> contextProvider) {
    this.okHttpClientProvider = okHttpClientProvider;
    this.contextProvider = contextProvider;
  }

  @Override
  public M3UFetcher get() {
    return newInstance(okHttpClientProvider.get(), contextProvider.get());
  }

  public static M3UFetcher_Factory create(Provider<OkHttpClient> okHttpClientProvider,
      Provider<Context> contextProvider) {
    return new M3UFetcher_Factory(okHttpClientProvider, contextProvider);
  }

  public static M3UFetcher newInstance(OkHttpClient okHttpClient, Context context) {
    return new M3UFetcher(okHttpClient, context);
  }
}
