package com.aircast.cast;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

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
public final class ChromecastProtocol_Factory implements Factory<ChromecastProtocol> {
  private final Provider<Context> contextProvider;

  private final Provider<CastRepository> castRepositoryProvider;

  public ChromecastProtocol_Factory(Provider<Context> contextProvider,
      Provider<CastRepository> castRepositoryProvider) {
    this.contextProvider = contextProvider;
    this.castRepositoryProvider = castRepositoryProvider;
  }

  @Override
  public ChromecastProtocol get() {
    return newInstance(contextProvider.get(), castRepositoryProvider.get());
  }

  public static ChromecastProtocol_Factory create(Provider<Context> contextProvider,
      Provider<CastRepository> castRepositoryProvider) {
    return new ChromecastProtocol_Factory(contextProvider, castRepositoryProvider);
  }

  public static ChromecastProtocol newInstance(Context context, CastRepository castRepository) {
    return new ChromecastProtocol(context, castRepository);
  }
}
