package com.aircast.subtitle;

import com.aircast.data.datastore.PreferencesRepository;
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
public final class AutoSubtitleManager_Factory implements Factory<AutoSubtitleManager> {
  private final Provider<OpenSubtitlesClient> openSubtitlesClientProvider;

  private final Provider<SubtitleParser> subtitleParserProvider;

  private final Provider<PreferencesRepository> prefsRepositoryProvider;

  public AutoSubtitleManager_Factory(Provider<OpenSubtitlesClient> openSubtitlesClientProvider,
      Provider<SubtitleParser> subtitleParserProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider) {
    this.openSubtitlesClientProvider = openSubtitlesClientProvider;
    this.subtitleParserProvider = subtitleParserProvider;
    this.prefsRepositoryProvider = prefsRepositoryProvider;
  }

  @Override
  public AutoSubtitleManager get() {
    return newInstance(openSubtitlesClientProvider.get(), subtitleParserProvider.get(), prefsRepositoryProvider.get());
  }

  public static AutoSubtitleManager_Factory create(
      Provider<OpenSubtitlesClient> openSubtitlesClientProvider,
      Provider<SubtitleParser> subtitleParserProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider) {
    return new AutoSubtitleManager_Factory(openSubtitlesClientProvider, subtitleParserProvider, prefsRepositoryProvider);
  }

  public static AutoSubtitleManager newInstance(OpenSubtitlesClient openSubtitlesClient,
      SubtitleParser subtitleParser, PreferencesRepository prefsRepository) {
    return new AutoSubtitleManager(openSubtitlesClient, subtitleParser, prefsRepository);
  }
}
