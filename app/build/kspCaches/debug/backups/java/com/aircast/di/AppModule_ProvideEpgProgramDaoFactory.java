package com.aircast.di;

import com.aircast.data.db.AirCastDatabase;
import com.aircast.data.db.EpgProgramDao;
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
public final class AppModule_ProvideEpgProgramDaoFactory implements Factory<EpgProgramDao> {
  private final Provider<AirCastDatabase> dbProvider;

  public AppModule_ProvideEpgProgramDaoFactory(Provider<AirCastDatabase> dbProvider) {
    this.dbProvider = dbProvider;
  }

  @Override
  public EpgProgramDao get() {
    return provideEpgProgramDao(dbProvider.get());
  }

  public static AppModule_ProvideEpgProgramDaoFactory create(Provider<AirCastDatabase> dbProvider) {
    return new AppModule_ProvideEpgProgramDaoFactory(dbProvider);
  }

  public static EpgProgramDao provideEpgProgramDao(AirCastDatabase db) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.provideEpgProgramDao(db));
  }
}
