package com.aircast.localmedia;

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
public final class LocalMediaServer_Factory implements Factory<LocalMediaServer> {
  private final Provider<Context> contextProvider;

  public LocalMediaServer_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public LocalMediaServer get() {
    return newInstance(contextProvider.get());
  }

  public static LocalMediaServer_Factory create(Provider<Context> contextProvider) {
    return new LocalMediaServer_Factory(contextProvider);
  }

  public static LocalMediaServer newInstance(Context context) {
    return new LocalMediaServer(context);
  }
}
