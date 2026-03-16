package com.aircast.ui.devices;

import com.aircast.data.datastore.PreferencesRepository;
import com.aircast.data.discovery.DeviceDiscoveryRepository;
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
public final class DevicesViewModel_Factory implements Factory<DevicesViewModel> {
  private final Provider<DeviceDiscoveryRepository> discoveryRepositoryProvider;

  private final Provider<PreferencesRepository> prefsRepositoryProvider;

  public DevicesViewModel_Factory(Provider<DeviceDiscoveryRepository> discoveryRepositoryProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider) {
    this.discoveryRepositoryProvider = discoveryRepositoryProvider;
    this.prefsRepositoryProvider = prefsRepositoryProvider;
  }

  @Override
  public DevicesViewModel get() {
    return newInstance(discoveryRepositoryProvider.get(), prefsRepositoryProvider.get());
  }

  public static DevicesViewModel_Factory create(
      Provider<DeviceDiscoveryRepository> discoveryRepositoryProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider) {
    return new DevicesViewModel_Factory(discoveryRepositoryProvider, prefsRepositoryProvider);
  }

  public static DevicesViewModel newInstance(DeviceDiscoveryRepository discoveryRepository,
      PreferencesRepository prefsRepository) {
    return new DevicesViewModel(discoveryRepository, prefsRepository);
  }
}
