package com.aircast.ui.cast;

import android.content.Context;
import com.aircast.cast.AirPlayProtocol;
import com.aircast.cast.CastRepository;
import com.aircast.cast.ChromecastProtocol;
import com.aircast.cast.DlnaProtocol;
import com.aircast.data.datastore.PreferencesRepository;
import com.aircast.data.db.HistoryDao;
import com.aircast.queue.QueueManager;
import com.aircast.queue.QueueRepository;
import com.aircast.queue.SleepTimerManager;
import com.aircast.subtitle.AutoSubtitleManager;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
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
public final class CastViewModel_Factory implements Factory<CastViewModel> {
  private final Provider<Context> contextProvider;

  private final Provider<CastRepository> castRepositoryProvider;

  private final Provider<ChromecastProtocol> chromecastProtocolProvider;

  private final Provider<DlnaProtocol> dlnaProtocolProvider;

  private final Provider<AirPlayProtocol> airPlayProtocolProvider;

  private final Provider<HistoryDao> historyDaoProvider;

  private final Provider<SleepTimerManager> sleepTimerManagerProvider;

  private final Provider<QueueManager> queueManagerProvider;

  private final Provider<QueueRepository> queueRepositoryProvider;

  private final Provider<PreferencesRepository> prefsRepositoryProvider;

  private final Provider<AutoSubtitleManager> autoSubtitleManagerProvider;

  public CastViewModel_Factory(Provider<Context> contextProvider,
      Provider<CastRepository> castRepositoryProvider,
      Provider<ChromecastProtocol> chromecastProtocolProvider,
      Provider<DlnaProtocol> dlnaProtocolProvider,
      Provider<AirPlayProtocol> airPlayProtocolProvider, Provider<HistoryDao> historyDaoProvider,
      Provider<SleepTimerManager> sleepTimerManagerProvider,
      Provider<QueueManager> queueManagerProvider,
      Provider<QueueRepository> queueRepositoryProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider,
      Provider<AutoSubtitleManager> autoSubtitleManagerProvider) {
    this.contextProvider = contextProvider;
    this.castRepositoryProvider = castRepositoryProvider;
    this.chromecastProtocolProvider = chromecastProtocolProvider;
    this.dlnaProtocolProvider = dlnaProtocolProvider;
    this.airPlayProtocolProvider = airPlayProtocolProvider;
    this.historyDaoProvider = historyDaoProvider;
    this.sleepTimerManagerProvider = sleepTimerManagerProvider;
    this.queueManagerProvider = queueManagerProvider;
    this.queueRepositoryProvider = queueRepositoryProvider;
    this.prefsRepositoryProvider = prefsRepositoryProvider;
    this.autoSubtitleManagerProvider = autoSubtitleManagerProvider;
  }

  @Override
  public CastViewModel get() {
    return newInstance(contextProvider.get(), castRepositoryProvider.get(), chromecastProtocolProvider.get(), dlnaProtocolProvider.get(), airPlayProtocolProvider.get(), historyDaoProvider.get(), sleepTimerManagerProvider.get(), queueManagerProvider.get(), queueRepositoryProvider.get(), prefsRepositoryProvider.get(), autoSubtitleManagerProvider.get());
  }

  public static CastViewModel_Factory create(Provider<Context> contextProvider,
      Provider<CastRepository> castRepositoryProvider,
      Provider<ChromecastProtocol> chromecastProtocolProvider,
      Provider<DlnaProtocol> dlnaProtocolProvider,
      Provider<AirPlayProtocol> airPlayProtocolProvider, Provider<HistoryDao> historyDaoProvider,
      Provider<SleepTimerManager> sleepTimerManagerProvider,
      Provider<QueueManager> queueManagerProvider,
      Provider<QueueRepository> queueRepositoryProvider,
      Provider<PreferencesRepository> prefsRepositoryProvider,
      Provider<AutoSubtitleManager> autoSubtitleManagerProvider) {
    return new CastViewModel_Factory(contextProvider, castRepositoryProvider, chromecastProtocolProvider, dlnaProtocolProvider, airPlayProtocolProvider, historyDaoProvider, sleepTimerManagerProvider, queueManagerProvider, queueRepositoryProvider, prefsRepositoryProvider, autoSubtitleManagerProvider);
  }

  public static CastViewModel newInstance(Context context, CastRepository castRepository,
      ChromecastProtocol chromecastProtocol, DlnaProtocol dlnaProtocol,
      AirPlayProtocol airPlayProtocol, HistoryDao historyDao, SleepTimerManager sleepTimerManager,
      QueueManager queueManager, QueueRepository queueRepository,
      PreferencesRepository prefsRepository, AutoSubtitleManager autoSubtitleManager) {
    return new CastViewModel(context, castRepository, chromecastProtocol, dlnaProtocol, airPlayProtocol, historyDao, sleepTimerManager, queueManager, queueRepository, prefsRepository, autoSubtitleManager);
  }
}
