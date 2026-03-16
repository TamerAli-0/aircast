package com.aircast.di;

import com.aircast.data.db.AirCastDatabase;
import com.aircast.data.db.HistoryDao;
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
public final class AppModule_ProvideHistoryDaoFactory implements Factory<HistoryDao> {
  private final Provider<AirCastDatabase> dbProvider;

  public AppModule_ProvideHistoryDaoFactory(Provider<AirCastDatabase> dbProvider) {
    this.dbProvider = dbProvider;
  }

  @Override
  public HistoryDao get() {
    return provideHistoryDao(dbProvider.get());
  }

  public static AppModule_ProvideHistoryDaoFactory create(Provider<AirCastDatabase> dbProvider) {
    return new AppModule_ProvideHistoryDaoFactory(dbProvider);
  }

  public static HistoryDao provideHistoryDao(AirCastDatabase db) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.provideHistoryDao(db));
  }
}
