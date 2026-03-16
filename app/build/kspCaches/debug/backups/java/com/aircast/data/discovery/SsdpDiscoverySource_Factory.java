package com.aircast.data.discovery;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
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
public final class SsdpDiscoverySource_Factory implements Factory<SsdpDiscoverySource> {
  @Override
  public SsdpDiscoverySource get() {
    return newInstance();
  }

  public static SsdpDiscoverySource_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static SsdpDiscoverySource newInstance() {
    return new SsdpDiscoverySource();
  }

  private static final class InstanceHolder {
    static final SsdpDiscoverySource_Factory INSTANCE = new SsdpDiscoverySource_Factory();
  }
}
