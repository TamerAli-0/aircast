package com.aircast.cast;

import com.aircast.data.discovery.SsdpDiscoverySource;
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
public final class DlnaProtocol_Factory implements Factory<DlnaProtocol> {
  private final Provider<SsdpDiscoverySource> discoverySourceProvider;

  public DlnaProtocol_Factory(Provider<SsdpDiscoverySource> discoverySourceProvider) {
    this.discoverySourceProvider = discoverySourceProvider;
  }

  @Override
  public DlnaProtocol get() {
    return newInstance(discoverySourceProvider.get());
  }

  public static DlnaProtocol_Factory create(Provider<SsdpDiscoverySource> discoverySourceProvider) {
    return new DlnaProtocol_Factory(discoverySourceProvider);
  }

  public static DlnaProtocol newInstance(SsdpDiscoverySource discoverySource) {
    return new DlnaProtocol(discoverySource);
  }
}
