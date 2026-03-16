package com.aircast.data.discovery;

import android.content.Context;
import com.aircast.data.datastore.PreferencesRepository;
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
public final class DeviceDiscoveryRepository_Factory implements Factory<DeviceDiscoveryRepository> {
  private final Provider<Context> contextProvider;

  private final Provider<NsdDiscoverySource> nsdSourceProvider;

  private final Provider<SsdpDiscoverySource> ssdpSourceProvider;

  private final Provider<AirPlayDiscoverySource> airPlaySourceProvider;

  private final Provider<PreferencesRepository> prefsRepositoryProvider;

  public DeviceDiscoveryRepository_Factory(Provider<Context> contextProvider,
      Provider<NsdDiscoverySource> nsdSourceProvider,
      Provider<SsdpDiscoverySource> ssdpSourceProvider,
      Provider<AirPlayDiscoverySource> airPlaySourceProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider) {
    this.contextProvider = contextProvider;
    this.nsdSourceProvider = nsdSourceProvider;
    this.ssdpSourceProvider = ssdpSourceProvider;
    this.airPlaySourceProvider = airPlaySourceProvider;
    this.prefsRepositoryProvider = prefsRepositoryProvider;
  }

  @Override
  public DeviceDiscoveryRepository get() {
    return newInstance(contextProvider.get(), nsdSourceProvider.get(), ssdpSourceProvider.get(), airPlaySourceProvider.get(), prefsRepositoryProvider.get());
  }

  public static DeviceDiscoveryRepository_Factory create(Provider<Context> contextProvider,
      Provider<NsdDiscoverySource> nsdSourceProvider,
      Provider<SsdpDiscoverySource> ssdpSourceProvider,
      Provider<AirPlayDiscoverySource> airPlaySourceProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider) {
    return new DeviceDiscoveryRepository_Factory(contextProvider, nsdSourceProvider, ssdpSourceProvider, airPlaySourceProvider, prefsRepositoryProvider);
  }

  public static DeviceDiscoveryRepository newInstance(Context context, NsdDiscoverySource nsdSource,
      SsdpDiscoverySource ssdpSource, AirPlayDiscoverySource airPlaySource,
      PreferencesRepository prefsRepository) {
    return new DeviceDiscoveryRepository(context, nsdSource, ssdpSource, airPlaySource, prefsRepository);
  }
}
