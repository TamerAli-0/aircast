package com.aircast.di;

import com.aircast.data.db.AirCastDatabase;
import com.aircast.data.db.IptvPlaylistDao;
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
public final class AppModule_ProvideIptvPlaylistDaoFactory implements Factory<IptvPlaylistDao> {
  private final Provider<AirCastDatabase> dbProvider;

  public AppModule_ProvideIptvPlaylistDaoFactory(Provider<AirCastDatabase> dbProvider) {
    this.dbProvider = dbProvider;
  }

  @Override
  public IptvPlaylistDao get() {
    return provideIptvPlaylistDao(dbProvider.get());
  }

  public static AppModule_ProvideIptvPlaylistDaoFactory create(
      Provider<AirCastDatabase> dbProvider) {
    return new AppModule_ProvideIptvPlaylistDaoFactory(dbProvider);
  }

  public static IptvPlaylistDao provideIptvPlaylistDao(AirCastDatabase db) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.provideIptvPlaylistDao(db));
  }
}
