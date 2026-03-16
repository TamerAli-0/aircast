package com.aircast.localmedia;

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
public final class LocalMediaViewModel_Factory implements Factory<LocalMediaViewModel> {
  private final Provider<LocalMediaRepository> repositoryProvider;

  private final Provider<LocalMediaServer> mediaServerProvider;

  public LocalMediaViewModel_Factory(Provider<LocalMediaRepository> repositoryProvider,
      Provider<LocalMediaServer> mediaServerProvider) {
    this.repositoryProvider = repositoryProvider;
    this.mediaServerProvider = mediaServerProvider;
  }

  @Override
  public LocalMediaViewModel get() {
    return newInstance(repositoryProvider.get(), mediaServerProvider.get());
  }

  public static LocalMediaViewModel_Factory create(
      Provider<LocalMediaRepository> repositoryProvider,
      Provider<LocalMediaServer> mediaServerProvider) {
    return new LocalMediaViewModel_Factory(repositoryProvider, mediaServerProvider);
  }

  public static LocalMediaViewModel newInstance(LocalMediaRepository repository,
      LocalMediaServer mediaServer) {
    return new LocalMediaViewModel(repository, mediaServer);
  }
}
