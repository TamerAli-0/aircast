package com.aircast.cast;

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
public final class MultiCastManager_Factory implements Factory<MultiCastManager> {
  private final Provider<ChromecastProtocol> chromecastProtocolProvider;

  private final Provider<DlnaProtocol> dlnaProtocolProvider;

  private final Provider<AirPlayProtocol> airPlayProtocolProvider;

  public MultiCastManager_Factory(Provider<ChromecastProtocol> chromecastProtocolProvider,
      Provider<DlnaProtocol> dlnaProtocolProvider,
      Provider<AirPlayProtocol> airPlayProtocolProvider) {
    this.chromecastProtocolProvider = chromecastProtocolProvider;
    this.dlnaProtocolProvider = dlnaProtocolProvider;
    this.airPlayProtocolProvider = airPlayProtocolProvider;
  }

  @Override
  public MultiCastManager get() {
    return newInstance(chromecastProtocolProvider.get(), dlnaProtocolProvider.get(), airPlayProtocolProvider.get());
  }

  public static MultiCastManager_Factory create(
      Provider<ChromecastProtocol> chromecastProtocolProvider,
      Provider<DlnaProtocol> dlnaProtocolProvider,
      Provider<AirPlayProtocol> airPlayProtocolProvider) {
    return new MultiCastManager_Factory(chromecastProtocolProvider, dlnaProtocolProvider, airPlayProtocolProvider);
  }

  public static MultiCastManager newInstance(ChromecastProtocol chromecastProtocol,
      DlnaProtocol dlnaProtocol, AirPlayProtocol airPlayProtocol) {
    return new MultiCastManager(chromecastProtocol, dlnaProtocol, airPlayProtocol);
  }
}
