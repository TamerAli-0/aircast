package com.aircast.di;

import androidx.datastore.core.DataStore;
import androidx.datastore.preferences.core.Preferences;
import com.aircast.data.datastore.PreferencesRepository;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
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
public final class AppModule_ProvidePreferencesRepositoryFactory implements Factory<PreferencesRepository> {
  private final Provider<DataStore<Preferences>> dataStoreProvider;

  public AppModule_ProvidePreferencesRepositoryFactory(
      Provider<DataStore<Preferences>> dataStoreProvider) {
    this.dataStoreProvider = dataStoreProvider;
  }

  @Override
  public PreferencesRepository get() {
    return providePreferencesRepository(dataStoreProvider.get());
  }

  public static AppModule_ProvidePreferencesRepositoryFactory create(
      Provider<DataStore<Preferences>> dataStoreProvider) {
    return new AppModule_ProvidePreferencesRepositoryFactory(dataStoreProvider);
  }

  public static PreferencesRepository providePreferencesRepository(
      DataStore<Preferences> dataStore) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.providePreferencesRepository(dataStore));
  }
}
