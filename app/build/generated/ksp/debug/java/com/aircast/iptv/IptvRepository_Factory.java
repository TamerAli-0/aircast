package com.aircast.iptv;

import com.aircast.data.db.EpgProgramDao;
import com.aircast.data.db.IptvChannelDao;
import com.aircast.data.db.IptvPlaylistDao;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import okhttp3.OkHttpClient;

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
public final class IptvRepository_Factory implements Factory<IptvRepository> {
  private final Provider<M3UFetcher> fetcherProvider;

  private final Provider<OkHttpClient> okHttpClientProvider;

  private final Provider<IptvPlaylistDao> playlistDaoProvider;

  private final Provider<IptvChannelDao> channelDaoProvider;

  private final Provider<EpgProgramDao> epgDaoProvider;

  public IptvRepository_Factory(Provider<M3UFetcher> fetcherProvider,
      Provider<OkHttpClient> okHttpClientProvider, Provider<IptvPlaylistDao> playlistDaoProvider,
      Provider<IptvChannelDao> channelDaoProvider, Provider<EpgProgramDao> epgDaoProvider) {
    this.fetcherProvider = fetcherProvider;
    this.okHttpClientProvider = okHttpClientProvider;
    this.playlistDaoProvider = playlistDaoProvider;
    this.channelDaoProvider = channelDaoProvider;
    this.epgDaoProvider = epgDaoProvider;
  }

  @Override
  public IptvRepository get() {
    return newInstance(fetcherProvider.get(), okHttpClientProvider.get(), playlistDaoProvider.get(), channelDaoProvider.get(), epgDaoProvider.get());
  }

  public static IptvRepository_Factory create(Provider<M3UFetcher> fetcherProvider,
      Provider<OkHttpClient> okHttpClientProvider, Provider<IptvPlaylistDao> playlistDaoProvider,
      Provider<IptvChannelDao> channelDaoProvider, Provider<EpgProgramDao> epgDaoProvider) {
    return new IptvRepository_Factory(fetcherProvider, okHttpClientProvider, playlistDaoProvider, channelDaoProvider, epgDaoProvider);
  }

  public static IptvRepository newInstance(M3UFetcher fetcher, OkHttpClient okHttpClient,
      IptvPlaylistDao playlistDao, IptvChannelDao channelDao, EpgProgramDao epgDao) {
    return new IptvRepository(fetcher, okHttpClient, playlistDao, channelDao, epgDao);
  }
}
