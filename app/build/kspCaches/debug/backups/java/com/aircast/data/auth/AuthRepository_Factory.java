package com.aircast.data.auth;

import androidx.credentials.CredentialManager;
import androidx.datastore.core.DataStore;
import androidx.datastore.preferences.core.Preferences;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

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
public final class AuthRepository_Factory implements Factory<AuthRepository> {
  private final Provider<CredentialManager> credentialManagerProvider;

  private final Provider<DataStore<Preferences>> dataStoreProvider;

  public AuthRepository_Factory(Provider<CredentialManager> credentialManagerProvider,
      Provider<DataStore<Preferences>> dataStoreProvider) {
    this.credentialManagerProvider = credentialManagerProvider;
    this.dataStoreProvider = dataStoreProvider;
  }

  @Override
  public AuthRepository get() {
    return newInstance(credentialManagerProvider.get(), dataStoreProvider.get());
  }

  public static AuthRepository_Factory create(Provider<CredentialManager> credentialManagerProvider,
      Provider<DataStore<Preferences>> dataStoreProvider) {
    return new AuthRepository_Factory(credentialManagerProvider, dataStoreProvider);
  }

  public static AuthRepository newInstance(CredentialManager credentialManager,
      DataStore<Preferences> dataStore) {
    return new AuthRepository(credentialManager, dataStore);
  }
}
