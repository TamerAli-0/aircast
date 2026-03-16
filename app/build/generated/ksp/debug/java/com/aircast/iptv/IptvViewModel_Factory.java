package com.aircast.iptv;

import com.aircast.data.db.EpgProgramDao;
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
public final class IptvViewModel_Factory implements Factory<IptvViewModel> {
  private final Provider<IptvRepository> repositoryProvider;

  private final Provider<EpgProgramDao> epgDaoProvider;

  public IptvViewModel_Factory(Provider<IptvRepository> repositoryProvider,
      Provider<EpgProgramDao> epgDaoProvider) {
    this.repositoryProvider = repositoryProvider;
    this.epgDaoProvider = epgDaoProvider;
  }

  @Override
  public IptvViewModel get() {
    return newInstance(repositoryProvider.get(), epgDaoProvider.get());
  }

  public static IptvViewModel_Factory create(Provider<IptvRepository> repositoryProvider,
      Provider<EpgProgramDao> epgDaoProvider) {
    return new IptvViewModel_Factory(repositoryProvider, epgDaoProvider);
  }

  public static IptvViewModel newInstance(IptvRepository repository, EpgProgramDao epgDao) {
    return new IptvViewModel(repository, epgDao);
  }
}
