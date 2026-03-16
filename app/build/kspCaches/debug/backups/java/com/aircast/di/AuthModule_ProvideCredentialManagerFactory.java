package com.aircast.di;

import android.content.Context;
import androidx.credentials.CredentialManager;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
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
public final class AuthModule_ProvideCredentialManagerFactory implements Factory<CredentialManager> {
  private final Provider<Context> ctxProvider;

  public AuthModule_ProvideCredentialManagerFactory(Provider<Context> ctxProvider) {
    this.ctxProvider = ctxProvider;
  }

  @Override
  public CredentialManager get() {
    return provideCredentialManager(ctxProvider.get());
  }

  public static AuthModule_ProvideCredentialManagerFactory create(Provider<Context> ctxProvider) {
    return new AuthModule_ProvideCredentialManagerFactory(ctxProvider);
  }

  public static CredentialManager provideCredentialManager(Context ctx) {
    return Preconditions.checkNotNullFromProvides(AuthModule.INSTANCE.provideCredentialManager(ctx));
  }
}
