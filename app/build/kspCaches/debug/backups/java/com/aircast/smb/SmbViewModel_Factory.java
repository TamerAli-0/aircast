package com.aircast.smb;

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
public final class SmbViewModel_Factory implements Factory<SmbViewModel> {
  private final Provider<SmbRepository> repositoryProvider;

  public SmbViewModel_Factory(Provider<SmbRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public SmbViewModel get() {
    return newInstance(repositoryProvider.get());
  }

  public static SmbViewModel_Factory create(Provider<SmbRepository> repositoryProvider) {
    return new SmbViewModel_Factory(repositoryProvider);
  }

  public static SmbViewModel newInstance(SmbRepository repository) {
    return new SmbViewModel(repository);
  }
}
