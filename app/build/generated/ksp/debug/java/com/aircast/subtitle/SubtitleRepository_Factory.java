package com.aircast.subtitle;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class SubtitleRepository_Factory implements Factory<SubtitleRepository> {
  private final Provider<Context> contextProvider;

  private final Provider<SubtitleParser> parserProvider;

  private final Provider<SubtitleFileServer> fileServerProvider;

  private final Provider<OpenSubtitlesClient> openSubtitlesClientProvider;

  public SubtitleRepository_Factory(Provider<Context> contextProvider,
      Provider<SubtitleParser> parserProvider, Provider<SubtitleFileServer> fileServerProvider,
      Provider<OpenSubtitlesClient> openSubtitlesClientProvider) {
    this.contextProvider = contextProvider;
    this.parserProvider = parserProvider;
    this.fileServerProvider = fileServerProvider;
    this.openSubtitlesClientProvider = openSubtitlesClientProvider;
  }

  @Override
  public SubtitleRepository get() {
    return newInstance(contextProvider.get(), parserProvider.get(), fileServerProvider.get(), openSubtitlesClientProvider.get());
  }

  public static SubtitleRepository_Factory create(Provider<Context> contextProvider,
      Provider<SubtitleParser> parserProvider, Provider<SubtitleFileServer> fileServerProvider,
      Provider<OpenSubtitlesClient> openSubtitlesClientProvider) {
    return new SubtitleRepository_Factory(contextProvider, parserProvider, fileServerProvider, openSubtitlesClientProvider);
  }

  public static SubtitleRepository newInstance(Context context, SubtitleParser parser,
      SubtitleFileServer fileServer, OpenSubtitlesClient openSubtitlesClient) {
    return new SubtitleRepository(context, parser, fileServer, openSubtitlesClient);
  }
}
