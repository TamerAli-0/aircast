package com.aircast.subtitle;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import okhttp3.OkHttpClient;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata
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
public final class OpenSubtitlesClient_Factory implements Factory<OpenSubtitlesClient> {
  private final Provider<OkHttpClient> okHttpClientProvider;

  public OpenSubtitlesClient_Factory(Provider<OkHttpClient> okHttpClientProvider) {
    this.okHttpClientProvider = okHttpClientProvider;
  }

  @Override
  public OpenSubtitlesClient get() {
    return newInstance(okHttpClientProvider.get());
  }

  public static OpenSubtitlesClient_Factory create(Provider<OkHttpClient> okHttpClientProvider) {
    return new OpenSubtitlesClient_Factory(okHttpClientProvider);
  }

  public static OpenSubtitlesClient newInstance(OkHttpClient okHttpClient) {
    return new OpenSubtitlesClient(okHttpClient);
  }
}
