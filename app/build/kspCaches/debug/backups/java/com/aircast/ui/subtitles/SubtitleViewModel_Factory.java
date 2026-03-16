package com.aircast.ui.subtitles;

import com.aircast.cast.CastRepository;
import com.aircast.cast.SubtitleChannel;
import com.aircast.data.datastore.PreferencesRepository;
import com.aircast.subtitle.AutoSubtitleManager;
import com.aircast.subtitle.SubtitleRepository;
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
public final class SubtitleViewModel_Factory implements Factory<SubtitleViewModel> {
  private final Provider<SubtitleRepository> subtitleRepositoryProvider;

  private final Provider<SubtitleChannel> subtitleChannelProvider;

  private final Provider<PreferencesRepository> preferencesRepositoryProvider;

  private final Provider<CastRepository> castRepositoryProvider;

  private final Provider<AutoSubtitleManager> autoSubtitleManagerProvider;

  public SubtitleViewModel_Factory(Provider<SubtitleRepository> subtitleRepositoryProvider,
      Provider<SubtitleChannel> subtitleChannelProvider,
      Provider<PreferencesRepository> preferencesRepositoryProvider,
      Provider<CastRepository> castRepositoryProvider,
      Provider<AutoSubtitleManager> autoSubtitleManagerProvider) {
    this.subtitleRepositoryProvider = subtitleRepositoryProvider;
    this.subtitleChannelProvider = subtitleChannelProvider;
    this.preferencesRepositoryProvider = preferencesRepositoryProvider;
    this.castRepositoryProvider = castRepositoryProvider;
    this.autoSubtitleManagerProvider = autoSubtitleManagerProvider;
  }

  @Override
  public SubtitleViewModel get() {
    return newInstance(subtitleRepositoryProvider.get(), subtitleChannelProvider.get(), preferencesRepositoryProvider.get(), castRepositoryProvider.get(), autoSubtitleManagerProvider.get());
  }

  public static SubtitleViewModel_Factory create(
      Provider<SubtitleRepository> subtitleRepositoryProvider,
      Provider<SubtitleChannel> subtitleChannelProvider,
      Provider<PreferencesRepository> preferencesRepositoryProvider,
      Provider<CastRepository> castRepositoryProvider,
      Provider<AutoSubtitleManager> autoSubtitleManagerProvider) {
    return new SubtitleViewModel_Factory(subtitleRepositoryProvider, subtitleChannelProvider, preferencesRepositoryProvider, castRepositoryProvider, autoSubtitleManagerProvider);
  }

  public static SubtitleViewModel newInstance(SubtitleRepository subtitleRepository,
      SubtitleChannel subtitleChannel, PreferencesRepository preferencesRepository,
      CastRepository castRepository, AutoSubtitleManager autoSubtitleManager) {
    return new SubtitleViewModel(subtitleRepository, subtitleChannel, preferencesRepository, castRepository, autoSubtitleManager);
  }
}
