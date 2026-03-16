package com.aircast.ui.settings;

import com.aircast.billing.BillingRepository;
import com.aircast.data.auth.AuthRepository;
import com.aircast.data.datastore.PreferencesRepository;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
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
public final class SettingsViewModel_Factory implements Factory<SettingsViewModel> {
  private final Provider<PreferencesRepository> prefsProvider;

  private final Provider<AuthRepository> authRepositoryProvider;

  private final Provider<BillingRepository> billingRepositoryProvider;

  public SettingsViewModel_Factory(Provider<PreferencesRepository> prefsProvider,
      Provider<AuthRepository> authRepositoryProvider,
      Provider<BillingRepository> billingRepositoryProvider) {
    this.prefsProvider = prefsProvider;
    this.authRepositoryProvider = authRepositoryProvider;
    this.billingRepositoryProvider = billingRepositoryProvider;
  }

  @Override
  public SettingsViewModel get() {
    return newInstance(prefsProvider.get(), authRepositoryProvider.get(), billingRepositoryProvider.get());
  }

  public static SettingsViewModel_Factory create(Provider<PreferencesRepository> prefsProvider,
      Provider<AuthRepository> authRepositoryProvider,
      Provider<BillingRepository> billingRepositoryProvider) {
    return new SettingsViewModel_Factory(prefsProvider, authRepositoryProvider, billingRepositoryProvider);
  }

  public static SettingsViewModel newInstance(PreferencesRepository prefs,
      AuthRepository authRepository, BillingRepository billingRepository) {
    return new SettingsViewModel(prefs, authRepository, billingRepository);
  }
}
