package com.aircast.di;

import com.aircast.data.db.AirCastDatabase;
import com.aircast.data.db.IptvChannelDao;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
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
public final class AppModule_ProvideIptvChannelDaoFactory implements Factory<IptvChannelDao> {
  private final Provider<AirCastDatabase> dbProvider;

  public AppModule_ProvideIptvChannelDaoFactory(Provider<AirCastDatabase> dbProvider) {
    this.dbProvider = dbProvider;
  }

  @Override
  public IptvChannelDao get() {
    return provideIptvChannelDao(dbProvider.get());
  }

  public static AppModule_ProvideIptvChannelDaoFactory create(
      Provider<AirCastDatabase> dbProvider) {
    return new AppModule_ProvideIptvChannelDaoFactory(dbProvider);
  }

  public static IptvChannelDao provideIptvChannelDao(AirCastDatabase db) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.provideIptvChannelDao(db));
  }
}
