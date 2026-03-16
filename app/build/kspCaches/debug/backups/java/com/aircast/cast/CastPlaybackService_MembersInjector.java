package com.aircast.cast;

import dagger.MembersInjector;
import dagger.internal.DaggerGenerated;
import dagger.internal.InjectedFieldSignature;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import javax.annotation.processing.Generated;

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
public final class CastPlaybackService_MembersInjector implements MembersInjector<CastPlaybackService> {
  private final Provider<CastRepository> castRepositoryProvider;

  public CastPlaybackService_MembersInjector(Provider<CastRepository> castRepositoryProvider) {
    this.castRepositoryProvider = castRepositoryProvider;
  }

  public static MembersInjector<CastPlaybackService> create(
      Provider<CastRepository> castRepositoryProvider) {
    return new CastPlaybackService_MembersInjector(castRepositoryProvider);
  }

  @Override
  public void injectMembers(CastPlaybackService instance) {
    injectCastRepository(instance, castRepositoryProvider.get());
  }

  @InjectedFieldSignature("com.aircast.cast.CastPlaybackService.castRepository")
  public static void injectCastRepository(CastPlaybackService instance,
      CastRepository castRepository) {
    instance.castRepository = castRepository;
  }
}
