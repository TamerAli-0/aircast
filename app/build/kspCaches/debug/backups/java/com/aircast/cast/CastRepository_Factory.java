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
public final class CastRepository_Factory implements Factory<CastRepository> {
  private final Provider<Context> contextProvider;

  public CastRepository_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public CastRepository get() {
    return newInstance(contextProvider.get());
  }

  public static CastRepository_Factory create(Provider<Context> contextProvider) {
    return new CastRepository_Factory(contextProvider);
  }

  public static CastRepository newInstance(Context context) {
    return new CastRepository(context);
  }
}
