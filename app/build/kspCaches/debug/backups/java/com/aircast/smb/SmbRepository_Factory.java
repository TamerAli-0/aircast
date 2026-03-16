package com.aircast.smb;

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
public final class SmbRepository_Factory implements Factory<SmbRepository> {
  private final Provider<Context> contextProvider;

  public SmbRepository_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public SmbRepository get() {
    return newInstance(contextProvider.get());
  }

  public static SmbRepository_Factory create(Provider<Context> contextProvider) {
    return new SmbRepository_Factory(contextProvider);
  }

  public static SmbRepository newInstance(Context context) {
    return new SmbRepository(context);
  }
}
