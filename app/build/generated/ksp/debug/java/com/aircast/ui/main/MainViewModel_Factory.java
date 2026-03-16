package com.aircast.ui.main;

import com.aircast.billing.BillingRepository;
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
public final class MainViewModel_Factory implements Factory<MainViewModel> {
  private final Provider<PreferencesRepository> prefsProvider;

  private final Provider<BillingRepository> billingRepositoryProvider;

  public MainViewModel_Factory(Provider<PreferencesRepository> prefsProvider,
      Provider<BillingRepository> billingRepositoryProvider) {
    this.prefsProvider = prefsProvider;
    this.billingRepositoryProvider = billingRepositoryProvider;
  }

  @Override
  public MainViewModel get() {
    return newInstance(prefsProvider.get(), billingRepositoryProvider.get());
  }

  public static MainViewModel_Factory create(Provider<PreferencesRepository> prefsProvider,
      Provider<BillingRepository> billingRepositoryProvider) {
    return new MainViewModel_Factory(prefsProvider, billingRepositoryProvider);
  }

  public static MainViewModel newInstance(PreferencesRepository prefs,
      BillingRepository billingRepository) {
    return new MainViewModel(prefs, billingRepository);
  }
}
