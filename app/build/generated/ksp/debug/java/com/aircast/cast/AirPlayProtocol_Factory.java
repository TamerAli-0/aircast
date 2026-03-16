package com.aircast.cast;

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
public final class AirPlayProtocol_Factory implements Factory<AirPlayProtocol> {
  private final Provider<OkHttpClient> httpClientProvider;

  public AirPlayProtocol_Factory(Provider<OkHttpClient> httpClientProvider) {
    this.httpClientProvider = httpClientProvider;
  }

  @Override
  public AirPlayProtocol get() {
    return newInstance(httpClientProvider.get());
  }

  public static AirPlayProtocol_Factory create(Provider<OkHttpClient> httpClientProvider) {
    return new AirPlayProtocol_Factory(httpClientProvider);
  }

  public static AirPlayProtocol newInstance(OkHttpClient httpClient) {
    return new AirPlayProtocol(httpClient);
  }
}
