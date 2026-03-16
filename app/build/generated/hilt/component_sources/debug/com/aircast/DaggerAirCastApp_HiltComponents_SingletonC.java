package com.aircast;

import android.app.Activity;
import android.app.Service;
import android.view.View;
import androidx.credentials.CredentialManager;
import androidx.datastore.core.DataStore;
import androidx.datastore.preferences.core.Preferences;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import com.aircast.billing.BillingRepository;
import com.aircast.cast.AirPlayProtocol;
import com.aircast.cast.CastPlaybackService;
import com.aircast.cast.CastPlaybackService_MembersInjector;
import com.aircast.cast.CastRepository;
import com.aircast.cast.ChromecastProtocol;
import com.aircast.cast.DlnaProtocol;
import com.aircast.cast.SubtitleChannel;
import com.aircast.data.auth.AuthRepository;
import com.aircast.data.datastore.PreferencesRepository;
import com.aircast.data.db.AirCastDatabase;
import com.aircast.data.db.BookmarkDao;
import com.aircast.data.db.EpgProgramDao;
import com.aircast.data.db.HistoryDao;
import com.aircast.data.db.IptvChannelDao;
import com.aircast.data.db.IptvPlaylistDao;
import com.aircast.data.discovery.AirPlayDiscoverySource;
import com.aircast.data.discovery.DeviceDiscoveryRepository;
import com.aircast.data.discovery.NsdDiscoverySource;
import com.aircast.data.discovery.SsdpDiscoverySource;
import com.aircast.di.AppModule_ProvideBookmarkDaoFactory;
import com.aircast.di.AppModule_ProvideDataStoreFactory;
import com.aircast.di.AppModule_ProvideDatabaseFactory;
import com.aircast.di.AppModule_ProvideEpgProgramDaoFactory;
import com.aircast.di.AppModule_ProvideHistoryDaoFactory;
import com.aircast.di.AppModule_ProvideIptvChannelDaoFactory;
import com.aircast.di.AppModule_ProvideIptvPlaylistDaoFactory;
import com.aircast.di.AppModule_ProvideOkHttpClientFactory;
import com.aircast.di.AppModule_ProvidePreferencesRepositoryFactory;
import com.aircast.di.AuthModule_ProvideCredentialManagerFactory;
import com.aircast.iptv.IptvRepository;
import com.aircast.iptv.IptvViewModel;
import com.aircast.iptv.IptvViewModel_HiltModules;
import com.aircast.iptv.IptvViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.iptv.IptvViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.iptv.M3UFetcher;
import com.aircast.localmedia.LocalMediaRepository;
import com.aircast.localmedia.LocalMediaServer;
import com.aircast.localmedia.LocalMediaViewModel;
import com.aircast.localmedia.LocalMediaViewModel_HiltModules;
import com.aircast.localmedia.LocalMediaViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.localmedia.LocalMediaViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.queue.QueueManager;
import com.aircast.queue.QueueRepository;
import com.aircast.queue.QueueViewModel;
import com.aircast.queue.QueueViewModel_HiltModules;
import com.aircast.queue.QueueViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.queue.QueueViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.queue.SleepTimerManager;
import com.aircast.smb.SmbRepository;
import com.aircast.smb.SmbViewModel;
import com.aircast.smb.SmbViewModel_HiltModules;
import com.aircast.smb.SmbViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.smb.SmbViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.spotify.SpotifyRepository;
import com.aircast.spotify.SpotifyViewModel;
import com.aircast.spotify.SpotifyViewModel_HiltModules;
import com.aircast.spotify.SpotifyViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.spotify.SpotifyViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.subtitle.AutoSubtitleManager;
import com.aircast.subtitle.OpenSubtitlesClient;
import com.aircast.subtitle.SubtitleFileServer;
import com.aircast.subtitle.SubtitleParser;
import com.aircast.subtitle.SubtitleRepository;
import com.aircast.ui.browser.BrowserViewModel;
import com.aircast.ui.browser.BrowserViewModel_HiltModules;
import com.aircast.ui.browser.BrowserViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.ui.browser.BrowserViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.ui.cast.CastViewModel;
import com.aircast.ui.cast.CastViewModel_HiltModules;
import com.aircast.ui.cast.CastViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.ui.cast.CastViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.ui.devices.DevicesViewModel;
import com.aircast.ui.devices.DevicesViewModel_HiltModules;
import com.aircast.ui.devices.DevicesViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.ui.devices.DevicesViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.ui.main.MainViewModel;
import com.aircast.ui.main.MainViewModel_HiltModules;
import com.aircast.ui.main.MainViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.ui.main.MainViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.ui.settings.SettingsViewModel;
import com.aircast.ui.settings.SettingsViewModel_HiltModules;
import com.aircast.ui.settings.SettingsViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.ui.settings.SettingsViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.aircast.ui.subtitles.SubtitleViewModel;
import com.aircast.ui.subtitles.SubtitleViewModel_HiltModules;
import com.aircast.ui.subtitles.SubtitleViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.aircast.ui.subtitles.SubtitleViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import dagger.hilt.android.ActivityRetainedLifecycle;
import dagger.hilt.android.ViewModelLifecycle;
import dagger.hilt.android.internal.builders.ActivityComponentBuilder;
import dagger.hilt.android.internal.builders.ActivityRetainedComponentBuilder;
import dagger.hilt.android.internal.builders.FragmentComponentBuilder;
import dagger.hilt.android.internal.builders.ServiceComponentBuilder;
import dagger.hilt.android.internal.builders.ViewComponentBuilder;
import dagger.hilt.android.internal.builders.ViewModelComponentBuilder;
import dagger.hilt.android.internal.builders.ViewWithFragmentComponentBuilder;
import dagger.hilt.android.internal.lifecycle.DefaultViewModelFactories;
import dagger.hilt.android.internal.lifecycle.DefaultViewModelFactories_InternalFactoryFactory_Factory;
import dagger.hilt.android.internal.managers.ActivityRetainedComponentManager_LifecycleModule_ProvideActivityRetainedLifecycleFactory;
import dagger.hilt.android.internal.managers.SavedStateHandleHolder;
import dagger.hilt.android.internal.modules.ApplicationContextModule;
import dagger.hilt.android.internal.modules.ApplicationContextModule_ProvideContextFactory;
import dagger.internal.DaggerGenerated;
import dagger.internal.DoubleCheck;
import dagger.internal.LazyClassKeyMap;
import dagger.internal.Preconditions;
import dagger.internal.Provider;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;
import okhttp3.OkHttpClient;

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
public final class DaggerAirCastApp_HiltComponents_SingletonC {
  private DaggerAirCastApp_HiltComponents_SingletonC() {
  }

  public static Builder builder() {
    return new Builder();
  }

  public static final class Builder {
    private ApplicationContextModule applicationContextModule;

    private Builder() {
    }

    public Builder applicationContextModule(ApplicationContextModule applicationContextModule) {
      this.applicationContextModule = Preconditions.checkNotNull(applicationContextModule);
      return this;
    }

    public AirCastApp_HiltComponents.SingletonC build() {
      Preconditions.checkBuilderRequirement(applicationContextModule, ApplicationContextModule.class);
      return new SingletonCImpl(applicationContextModule);
    }
  }

  private static final class ActivityRetainedCBuilder implements AirCastApp_HiltComponents.ActivityRetainedC.Builder {
    private final SingletonCImpl singletonCImpl;

    private SavedStateHandleHolder savedStateHandleHolder;

    private ActivityRetainedCBuilder(SingletonCImpl singletonCImpl) {
      this.singletonCImpl = singletonCImpl;
    }

    @Override
    public ActivityRetainedCBuilder savedStateHandleHolder(
        SavedStateHandleHolder savedStateHandleHolder) {
      this.savedStateHandleHolder = Preconditions.checkNotNull(savedStateHandleHolder);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.ActivityRetainedC build() {
      Preconditions.checkBuilderRequirement(savedStateHandleHolder, SavedStateHandleHolder.class);
      return new ActivityRetainedCImpl(singletonCImpl, savedStateHandleHolder);
    }
  }

  private static final class ActivityCBuilder implements AirCastApp_HiltComponents.ActivityC.Builder {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private Activity activity;

    private ActivityCBuilder(SingletonCImpl singletonCImpl,
        ActivityRetainedCImpl activityRetainedCImpl) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
    }

    @Override
    public ActivityCBuilder activity(Activity activity) {
      this.activity = Preconditions.checkNotNull(activity);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.ActivityC build() {
      Preconditions.checkBuilderRequirement(activity, Activity.class);
      return new ActivityCImpl(singletonCImpl, activityRetainedCImpl, activity);
    }
  }

  private static final class FragmentCBuilder implements AirCastApp_HiltComponents.FragmentC.Builder {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private Fragment fragment;

    private FragmentCBuilder(SingletonCImpl singletonCImpl,
        ActivityRetainedCImpl activityRetainedCImpl, ActivityCImpl activityCImpl) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
    }

    @Override
    public FragmentCBuilder fragment(Fragment fragment) {
      this.fragment = Preconditions.checkNotNull(fragment);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.FragmentC build() {
      Preconditions.checkBuilderRequirement(fragment, Fragment.class);
      return new FragmentCImpl(singletonCImpl, activityRetainedCImpl, activityCImpl, fragment);
    }
  }

  private static final class ViewWithFragmentCBuilder implements AirCastApp_HiltComponents.ViewWithFragmentC.Builder {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final FragmentCImpl fragmentCImpl;

    private View view;

    private ViewWithFragmentCBuilder(SingletonCImpl singletonCImpl,
        ActivityRetainedCImpl activityRetainedCImpl, ActivityCImpl activityCImpl,
        FragmentCImpl fragmentCImpl) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
      this.fragmentCImpl = fragmentCImpl;
    }

    @Override
    public ViewWithFragmentCBuilder view(View view) {
      this.view = Preconditions.checkNotNull(view);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.ViewWithFragmentC build() {
      Preconditions.checkBuilderRequirement(view, View.class);
      return new ViewWithFragmentCImpl(singletonCImpl, activityRetainedCImpl, activityCImpl, fragmentCImpl, view);
    }
  }

  private static final class ViewCBuilder implements AirCastApp_HiltComponents.ViewC.Builder {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private View view;

    private ViewCBuilder(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
    }

    @Override
    public ViewCBuilder view(View view) {
      this.view = Preconditions.checkNotNull(view);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.ViewC build() {
      Preconditions.checkBuilderRequirement(view, View.class);
      return new ViewCImpl(singletonCImpl, activityRetainedCImpl, activityCImpl, view);
    }
  }

  private static final class ViewModelCBuilder implements AirCastApp_HiltComponents.ViewModelC.Builder {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private SavedStateHandle savedStateHandle;

    private ViewModelLifecycle viewModelLifecycle;

    private ViewModelCBuilder(SingletonCImpl singletonCImpl,
        ActivityRetainedCImpl activityRetainedCImpl) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
    }

    @Override
    public ViewModelCBuilder savedStateHandle(SavedStateHandle handle) {
      this.savedStateHandle = Preconditions.checkNotNull(handle);
      return this;
    }

    @Override
    public ViewModelCBuilder viewModelLifecycle(ViewModelLifecycle viewModelLifecycle) {
      this.viewModelLifecycle = Preconditions.checkNotNull(viewModelLifecycle);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.ViewModelC build() {
      Preconditions.checkBuilderRequirement(savedStateHandle, SavedStateHandle.class);
      Preconditions.checkBuilderRequirement(viewModelLifecycle, ViewModelLifecycle.class);
      return new ViewModelCImpl(singletonCImpl, activityRetainedCImpl, savedStateHandle, viewModelLifecycle);
    }
  }

  private static final class ServiceCBuilder implements AirCastApp_HiltComponents.ServiceC.Builder {
    private final SingletonCImpl singletonCImpl;

    private Service service;

    private ServiceCBuilder(SingletonCImpl singletonCImpl) {
      this.singletonCImpl = singletonCImpl;
    }

    @Override
    public ServiceCBuilder service(Service service) {
      this.service = Preconditions.checkNotNull(service);
      return this;
    }

    @Override
    public AirCastApp_HiltComponents.ServiceC build() {
      Preconditions.checkBuilderRequirement(service, Service.class);
      return new ServiceCImpl(singletonCImpl, service);
    }
  }

  private static final class ViewWithFragmentCImpl extends AirCastApp_HiltComponents.ViewWithFragmentC {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final FragmentCImpl fragmentCImpl;

    private final ViewWithFragmentCImpl viewWithFragmentCImpl = this;

    ViewWithFragmentCImpl(SingletonCImpl singletonCImpl,
        ActivityRetainedCImpl activityRetainedCImpl, ActivityCImpl activityCImpl,
        FragmentCImpl fragmentCImpl, View viewParam) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
      this.fragmentCImpl = fragmentCImpl;


    }
  }

  private static final class FragmentCImpl extends AirCastApp_HiltComponents.FragmentC {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final FragmentCImpl fragmentCImpl = this;

    FragmentCImpl(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl, Fragment fragmentParam) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;


    }

    @Override
    public DefaultViewModelFactories.InternalFactoryFactory getHiltInternalFactoryFactory() {
      return activityCImpl.getHiltInternalFactoryFactory();
    }

    @Override
    public ViewWithFragmentComponentBuilder viewWithFragmentComponentBuilder() {
      return new ViewWithFragmentCBuilder(singletonCImpl, activityRetainedCImpl, activityCImpl, fragmentCImpl);
    }
  }

  private static final class ViewCImpl extends AirCastApp_HiltComponents.ViewC {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final ViewCImpl viewCImpl = this;

    ViewCImpl(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl, View viewParam) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;


    }
  }

  private static final class ActivityCImpl extends AirCastApp_HiltComponents.ActivityC {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl = this;

    ActivityCImpl(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
        Activity activityParam) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;


    }

    @Override
    public void injectMainActivity(MainActivity mainActivity) {
      injectMainActivity2(mainActivity);
    }

    @Override
    public DefaultViewModelFactories.InternalFactoryFactory getHiltInternalFactoryFactory() {
      return DefaultViewModelFactories_InternalFactoryFactory_Factory.newInstance(getViewModelKeys(), new ViewModelCBuilder(singletonCImpl, activityRetainedCImpl));
    }

    @Override
    public Map<Class<?>, Boolean> getViewModelKeys() {
      return LazyClassKeyMap.<Boolean>of(ImmutableMap.<String, Boolean>builderWithExpectedSize(11).put(BrowserViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, BrowserViewModel_HiltModules.KeyModule.provide()).put(CastViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, CastViewModel_HiltModules.KeyModule.provide()).put(DevicesViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, DevicesViewModel_HiltModules.KeyModule.provide()).put(IptvViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, IptvViewModel_HiltModules.KeyModule.provide()).put(LocalMediaViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, LocalMediaViewModel_HiltModules.KeyModule.provide()).put(MainViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, MainViewModel_HiltModules.KeyModule.provide()).put(QueueViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, QueueViewModel_HiltModules.KeyModule.provide()).put(SettingsViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, SettingsViewModel_HiltModules.KeyModule.provide()).put(SmbViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, SmbViewModel_HiltModules.KeyModule.provide()).put(SpotifyViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, SpotifyViewModel_HiltModules.KeyModule.provide()).put(SubtitleViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, SubtitleViewModel_HiltModules.KeyModule.provide()).build());
    }

    @Override
    public ViewModelComponentBuilder getViewModelComponentBuilder() {
      return new ViewModelCBuilder(singletonCImpl, activityRetainedCImpl);
    }

    @Override
    public FragmentComponentBuilder fragmentComponentBuilder() {
      return new FragmentCBuilder(singletonCImpl, activityRetainedCImpl, activityCImpl);
    }

    @Override
    public ViewComponentBuilder viewComponentBuilder() {
      return new ViewCBuilder(singletonCImpl, activityRetainedCImpl, activityCImpl);
    }

    @CanIgnoreReturnValue
    private MainActivity injectMainActivity2(MainActivity instance) {
      MainActivity_MembersInjector.injectBillingRepository(instance, singletonCImpl.billingRepositoryProvider.get());
      return instance;
    }
  }

  private static final class ViewModelCImpl extends AirCastApp_HiltComponents.ViewModelC {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ViewModelCImpl viewModelCImpl = this;

    Provider<BrowserViewModel> browserViewModelProvider;

    Provider<CastViewModel> castViewModelProvider;

    Provider<DevicesViewModel> devicesViewModelProvider;

    Provider<IptvViewModel> iptvViewModelProvider;

    Provider<LocalMediaViewModel> localMediaViewModelProvider;

    Provider<MainViewModel> mainViewModelProvider;

    Provider<QueueViewModel> queueViewModelProvider;

    Provider<SettingsViewModel> settingsViewModelProvider;

    Provider<SmbViewModel> smbViewModelProvider;

    Provider<SpotifyViewModel> spotifyViewModelProvider;

    Provider<SubtitleViewModel> subtitleViewModelProvider;

    ViewModelCImpl(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
        SavedStateHandle savedStateHandleParam, ViewModelLifecycle viewModelLifecycleParam) {
      this.singletonCImpl = singletonCImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;

      initialize(savedStateHandleParam, viewModelLifecycleParam);

    }

    @SuppressWarnings("unchecked")
    private void initialize(final SavedStateHandle savedStateHandleParam,
        final ViewModelLifecycle viewModelLifecycleParam) {
      this.browserViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 0);
      this.castViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 1);
      this.devicesViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 2);
      this.iptvViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 3);
      this.localMediaViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 4);
      this.mainViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 5);
      this.queueViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 6);
      this.settingsViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 7);
      this.smbViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 8);
      this.spotifyViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 9);
      this.subtitleViewModelProvider = new SwitchingProvider<>(singletonCImpl, activityRetainedCImpl, viewModelCImpl, 10);
    }

    @Override
    public Map<Class<?>, javax.inject.Provider<ViewModel>> getHiltViewModelMap() {
      return LazyClassKeyMap.<javax.inject.Provider<ViewModel>>of(ImmutableMap.<String, javax.inject.Provider<ViewModel>>builderWithExpectedSize(11).put(BrowserViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (browserViewModelProvider))).put(CastViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (castViewModelProvider))).put(DevicesViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (devicesViewModelProvider))).put(IptvViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (iptvViewModelProvider))).put(LocalMediaViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (localMediaViewModelProvider))).put(MainViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (mainViewModelProvider))).put(QueueViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (queueViewModelProvider))).put(SettingsViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (settingsViewModelProvider))).put(SmbViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (smbViewModelProvider))).put(SpotifyViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (spotifyViewModelProvider))).put(SubtitleViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (subtitleViewModelProvider))).build());
    }

    @Override
    public Map<Class<?>, Object> getHiltViewModelAssistedMap() {
      return ImmutableMap.<Class<?>, Object>of();
    }

    private static final class SwitchingProvider<T> implements Provider<T> {
      private final SingletonCImpl singletonCImpl;

      private final ActivityRetainedCImpl activityRetainedCImpl;

      private final ViewModelCImpl viewModelCImpl;

      private final int id;

      SwitchingProvider(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
          ViewModelCImpl viewModelCImpl, int id) {
        this.singletonCImpl = singletonCImpl;
        this.activityRetainedCImpl = activityRetainedCImpl;
        this.viewModelCImpl = viewModelCImpl;
        this.id = id;
      }

      @SuppressWarnings("unchecked")
      @Override
      public T get() {
        switch (id) {
          case 0: // com.aircast.ui.browser.BrowserViewModel
          return (T) new BrowserViewModel(singletonCImpl.provideHistoryDaoProvider.get(), singletonCImpl.provideBookmarkDaoProvider.get());

          case 1: // com.aircast.ui.cast.CastViewModel
          return (T) new CastViewModel(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule), singletonCImpl.castRepositoryProvider.get(), singletonCImpl.chromecastProtocolProvider.get(), singletonCImpl.dlnaProtocolProvider.get(), singletonCImpl.airPlayProtocolProvider.get(), singletonCImpl.provideHistoryDaoProvider.get(), singletonCImpl.sleepTimerManagerProvider.get(), singletonCImpl.queueManagerProvider.get(), singletonCImpl.queueRepositoryProvider.get(), singletonCImpl.providePreferencesRepositoryProvider.get(), singletonCImpl.autoSubtitleManagerProvider.get());

          case 2: // com.aircast.ui.devices.DevicesViewModel
          return (T) new DevicesViewModel(singletonCImpl.deviceDiscoveryRepositoryProvider.get(), singletonCImpl.providePreferencesRepositoryProvider.get());

          case 3: // com.aircast.iptv.IptvViewModel
          return (T) new IptvViewModel(singletonCImpl.iptvRepositoryProvider.get(), singletonCImpl.provideEpgProgramDaoProvider.get());

          case 4: // com.aircast.localmedia.LocalMediaViewModel
          return (T) new LocalMediaViewModel(singletonCImpl.localMediaRepositoryProvider.get(), singletonCImpl.localMediaServerProvider.get());

          case 5: // com.aircast.ui.main.MainViewModel
          return (T) new MainViewModel(singletonCImpl.providePreferencesRepositoryProvider.get(), singletonCImpl.billingRepositoryProvider.get());

          case 6: // com.aircast.queue.QueueViewModel
          return (T) new QueueViewModel(singletonCImpl.queueRepositoryProvider.get());

          case 7: // com.aircast.ui.settings.SettingsViewModel
          return (T) new SettingsViewModel(singletonCImpl.providePreferencesRepositoryProvider.get(), singletonCImpl.authRepositoryProvider.get(), singletonCImpl.billingRepositoryProvider.get());

          case 8: // com.aircast.smb.SmbViewModel
          return (T) new SmbViewModel(singletonCImpl.smbRepositoryProvider.get());

          case 9: // com.aircast.spotify.SpotifyViewModel
          return (T) new SpotifyViewModel(singletonCImpl.spotifyRepositoryProvider.get());

          case 10: // com.aircast.ui.subtitles.SubtitleViewModel
          return (T) new SubtitleViewModel(singletonCImpl.subtitleRepositoryProvider.get(), singletonCImpl.subtitleChannelProvider.get(), singletonCImpl.providePreferencesRepositoryProvider.get(), singletonCImpl.castRepositoryProvider.get(), singletonCImpl.autoSubtitleManagerProvider.get());

          default: throw new AssertionError(id);
        }
      }
    }
  }

  private static final class ActivityRetainedCImpl extends AirCastApp_HiltComponents.ActivityRetainedC {
    private final SingletonCImpl singletonCImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl = this;

    Provider<ActivityRetainedLifecycle> provideActivityRetainedLifecycleProvider;

    ActivityRetainedCImpl(SingletonCImpl singletonCImpl,
        SavedStateHandleHolder savedStateHandleHolderParam) {
      this.singletonCImpl = singletonCImpl;

      initialize(savedStateHandleHolderParam);

    }

    @SuppressWarnings("unchecked")
    private void initialize(final SavedStateHandleHolder savedStateHandleHolderParam) {
      this.provideActivityRetainedLifecycleProvider = DoubleCheck.provider(new SwitchingProvider<ActivityRetainedLifecycle>(singletonCImpl, activityRetainedCImpl, 0));
    }

    @Override
    public ActivityComponentBuilder activityComponentBuilder() {
      return new ActivityCBuilder(singletonCImpl, activityRetainedCImpl);
    }

    @Override
    public ActivityRetainedLifecycle getActivityRetainedLifecycle() {
      return provideActivityRetainedLifecycleProvider.get();
    }

    private static final class SwitchingProvider<T> implements Provider<T> {
      private final SingletonCImpl singletonCImpl;

      private final ActivityRetainedCImpl activityRetainedCImpl;

      private final int id;

      SwitchingProvider(SingletonCImpl singletonCImpl, ActivityRetainedCImpl activityRetainedCImpl,
          int id) {
        this.singletonCImpl = singletonCImpl;
        this.activityRetainedCImpl = activityRetainedCImpl;
        this.id = id;
      }

      @SuppressWarnings("unchecked")
      @Override
      public T get() {
        switch (id) {
          case 0: // dagger.hilt.android.ActivityRetainedLifecycle
          return (T) ActivityRetainedComponentManager_LifecycleModule_ProvideActivityRetainedLifecycleFactory.provideActivityRetainedLifecycle();

          default: throw new AssertionError(id);
        }
      }
    }
  }

  private static final class ServiceCImpl extends AirCastApp_HiltComponents.ServiceC {
    private final SingletonCImpl singletonCImpl;

    private final ServiceCImpl serviceCImpl = this;

    ServiceCImpl(SingletonCImpl singletonCImpl, Service serviceParam) {
      this.singletonCImpl = singletonCImpl;


    }

    @Override
    public void injectCastPlaybackService(CastPlaybackService castPlaybackService) {
      injectCastPlaybackService2(castPlaybackService);
    }

    @CanIgnoreReturnValue
    private CastPlaybackService injectCastPlaybackService2(CastPlaybackService instance) {
      CastPlaybackService_MembersInjector.injectCastRepository(instance, singletonCImpl.castRepositoryProvider.get());
      return instance;
    }
  }

  private static final class SingletonCImpl extends AirCastApp_HiltComponents.SingletonC {
    private final ApplicationContextModule applicationContextModule;

    private final SingletonCImpl singletonCImpl = this;

    Provider<BillingRepository> billingRepositoryProvider;

    Provider<AirCastDatabase> provideDatabaseProvider;

    Provider<HistoryDao> provideHistoryDaoProvider;

    Provider<BookmarkDao> provideBookmarkDaoProvider;

    Provider<CastRepository> castRepositoryProvider;

    Provider<ChromecastProtocol> chromecastProtocolProvider;

    Provider<SsdpDiscoverySource> ssdpDiscoverySourceProvider;

    Provider<DlnaProtocol> dlnaProtocolProvider;

    Provider<OkHttpClient> provideOkHttpClientProvider;

    Provider<AirPlayProtocol> airPlayProtocolProvider;

    Provider<SleepTimerManager> sleepTimerManagerProvider;

    Provider<QueueRepository> queueRepositoryProvider;

    Provider<QueueManager> queueManagerProvider;

    Provider<DataStore<Preferences>> provideDataStoreProvider;

    Provider<PreferencesRepository> providePreferencesRepositoryProvider;

    Provider<OpenSubtitlesClient> openSubtitlesClientProvider;

    Provider<SubtitleParser> subtitleParserProvider;

    Provider<AutoSubtitleManager> autoSubtitleManagerProvider;

    Provider<NsdDiscoverySource> nsdDiscoverySourceProvider;

    Provider<AirPlayDiscoverySource> airPlayDiscoverySourceProvider;

    Provider<DeviceDiscoveryRepository> deviceDiscoveryRepositoryProvider;

    Provider<M3UFetcher> m3UFetcherProvider;

    Provider<IptvPlaylistDao> provideIptvPlaylistDaoProvider;

    Provider<IptvChannelDao> provideIptvChannelDaoProvider;

    Provider<EpgProgramDao> provideEpgProgramDaoProvider;

    Provider<IptvRepository> iptvRepositoryProvider;

    Provider<LocalMediaRepository> localMediaRepositoryProvider;

    Provider<LocalMediaServer> localMediaServerProvider;

    Provider<CredentialManager> provideCredentialManagerProvider;

    Provider<AuthRepository> authRepositoryProvider;

    Provider<SmbRepository> smbRepositoryProvider;

    Provider<SpotifyRepository> spotifyRepositoryProvider;

    Provider<SubtitleFileServer> subtitleFileServerProvider;

    Provider<SubtitleRepository> subtitleRepositoryProvider;

    Provider<SubtitleChannel> subtitleChannelProvider;

    SingletonCImpl(ApplicationContextModule applicationContextModuleParam) {
      this.applicationContextModule = applicationContextModuleParam;
      initialize(applicationContextModuleParam);
      initialize2(applicationContextModuleParam);

    }

    @SuppressWarnings("unchecked")
    private void initialize(final ApplicationContextModule applicationContextModuleParam) {
      this.billingRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<BillingRepository>(singletonCImpl, 0));
      this.provideDatabaseProvider = DoubleCheck.provider(new SwitchingProvider<AirCastDatabase>(singletonCImpl, 2));
      this.provideHistoryDaoProvider = DoubleCheck.provider(new SwitchingProvider<HistoryDao>(singletonCImpl, 1));
      this.provideBookmarkDaoProvider = DoubleCheck.provider(new SwitchingProvider<BookmarkDao>(singletonCImpl, 3));
      this.castRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<CastRepository>(singletonCImpl, 4));
      this.chromecastProtocolProvider = DoubleCheck.provider(new SwitchingProvider<ChromecastProtocol>(singletonCImpl, 5));
      this.ssdpDiscoverySourceProvider = DoubleCheck.provider(new SwitchingProvider<SsdpDiscoverySource>(singletonCImpl, 7));
      this.dlnaProtocolProvider = DoubleCheck.provider(new SwitchingProvider<DlnaProtocol>(singletonCImpl, 6));
      this.provideOkHttpClientProvider = DoubleCheck.provider(new SwitchingProvider<OkHttpClient>(singletonCImpl, 9));
      this.airPlayProtocolProvider = DoubleCheck.provider(new SwitchingProvider<AirPlayProtocol>(singletonCImpl, 8));
      this.sleepTimerManagerProvider = DoubleCheck.provider(new SwitchingProvider<SleepTimerManager>(singletonCImpl, 10));
      this.queueRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<QueueRepository>(singletonCImpl, 12));
      this.queueManagerProvider = DoubleCheck.provider(new SwitchingProvider<QueueManager>(singletonCImpl, 11));
      this.provideDataStoreProvider = DoubleCheck.provider(new SwitchingProvider<DataStore<Preferences>>(singletonCImpl, 14));
      this.providePreferencesRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<PreferencesRepository>(singletonCImpl, 13));
      this.openSubtitlesClientProvider = DoubleCheck.provider(new SwitchingProvider<OpenSubtitlesClient>(singletonCImpl, 16));
      this.subtitleParserProvider = DoubleCheck.provider(new SwitchingProvider<SubtitleParser>(singletonCImpl, 17));
      this.autoSubtitleManagerProvider = DoubleCheck.provider(new SwitchingProvider<AutoSubtitleManager>(singletonCImpl, 15));
      this.nsdDiscoverySourceProvider = DoubleCheck.provider(new SwitchingProvider<NsdDiscoverySource>(singletonCImpl, 19));
      this.airPlayDiscoverySourceProvider = DoubleCheck.provider(new SwitchingProvider<AirPlayDiscoverySource>(singletonCImpl, 20));
      this.deviceDiscoveryRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<DeviceDiscoveryRepository>(singletonCImpl, 18));
      this.m3UFetcherProvider = DoubleCheck.provider(new SwitchingProvider<M3UFetcher>(singletonCImpl, 22));
      this.provideIptvPlaylistDaoProvider = DoubleCheck.provider(new SwitchingProvider<IptvPlaylistDao>(singletonCImpl, 23));
      this.provideIptvChannelDaoProvider = DoubleCheck.provider(new SwitchingProvider<IptvChannelDao>(singletonCImpl, 24));
      this.provideEpgProgramDaoProvider = DoubleCheck.provider(new SwitchingProvider<EpgProgramDao>(singletonCImpl, 25));
    }

    @SuppressWarnings("unchecked")
    private void initialize2(final ApplicationContextModule applicationContextModuleParam) {
      this.iptvRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<IptvRepository>(singletonCImpl, 21));
      this.localMediaRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<LocalMediaRepository>(singletonCImpl, 26));
      this.localMediaServerProvider = DoubleCheck.provider(new SwitchingProvider<LocalMediaServer>(singletonCImpl, 27));
      this.provideCredentialManagerProvider = DoubleCheck.provider(new SwitchingProvider<CredentialManager>(singletonCImpl, 29));
      this.authRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<AuthRepository>(singletonCImpl, 28));
      this.smbRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<SmbRepository>(singletonCImpl, 30));
      this.spotifyRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<SpotifyRepository>(singletonCImpl, 31));
      this.subtitleFileServerProvider = DoubleCheck.provider(new SwitchingProvider<SubtitleFileServer>(singletonCImpl, 33));
      this.subtitleRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<SubtitleRepository>(singletonCImpl, 32));
      this.subtitleChannelProvider = DoubleCheck.provider(new SwitchingProvider<SubtitleChannel>(singletonCImpl, 34));
    }

    @Override
    public void injectAirCastApp(AirCastApp airCastApp) {
      injectAirCastApp2(airCastApp);
    }

    @Override
    public Set<Boolean> getDisableFragmentGetContextFix() {
      return ImmutableSet.<Boolean>of();
    }

    @Override
    public ActivityRetainedComponentBuilder retainedComponentBuilder() {
      return new ActivityRetainedCBuilder(singletonCImpl);
    }

    @Override
    public ServiceComponentBuilder serviceComponentBuilder() {
      return new ServiceCBuilder(singletonCImpl);
    }

    @CanIgnoreReturnValue
    private AirCastApp injectAirCastApp2(AirCastApp instance) {
      AirCastApp_MembersInjector.injectBillingRepository(instance, billingRepositoryProvider.get());
      return instance;
    }

    private static final class SwitchingProvider<T> implements Provider<T> {
      private final SingletonCImpl singletonCImpl;

      private final int id;

      SwitchingProvider(SingletonCImpl singletonCImpl, int id) {
        this.singletonCImpl = singletonCImpl;
        this.id = id;
      }

      @SuppressWarnings("unchecked")
      @Override
      public T get() {
        switch (id) {
          case 0: // com.aircast.billing.BillingRepository
          return (T) new BillingRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 1: // com.aircast.data.db.HistoryDao
          return (T) AppModule_ProvideHistoryDaoFactory.provideHistoryDao(singletonCImpl.provideDatabaseProvider.get());

          case 2: // com.aircast.data.db.AirCastDatabase
          return (T) AppModule_ProvideDatabaseFactory.provideDatabase(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 3: // com.aircast.data.db.BookmarkDao
          return (T) AppModule_ProvideBookmarkDaoFactory.provideBookmarkDao(singletonCImpl.provideDatabaseProvider.get());

          case 4: // com.aircast.cast.CastRepository
          return (T) new CastRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 5: // com.aircast.cast.ChromecastProtocol
          return (T) new ChromecastProtocol(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule), singletonCImpl.castRepositoryProvider.get());

          case 6: // com.aircast.cast.DlnaProtocol
          return (T) new DlnaProtocol(singletonCImpl.ssdpDiscoverySourceProvider.get());

          case 7: // com.aircast.data.discovery.SsdpDiscoverySource
          return (T) new SsdpDiscoverySource();

          case 8: // com.aircast.cast.AirPlayProtocol
          return (T) new AirPlayProtocol(singletonCImpl.provideOkHttpClientProvider.get());

          case 9: // okhttp3.OkHttpClient
          return (T) AppModule_ProvideOkHttpClientFactory.provideOkHttpClient();

          case 10: // com.aircast.queue.SleepTimerManager
          return (T) new SleepTimerManager();

          case 11: // com.aircast.queue.QueueManager
          return (T) new QueueManager(singletonCImpl.queueRepositoryProvider.get());

          case 12: // com.aircast.queue.QueueRepository
          return (T) new QueueRepository();

          case 13: // com.aircast.data.datastore.PreferencesRepository
          return (T) AppModule_ProvidePreferencesRepositoryFactory.providePreferencesRepository(singletonCImpl.provideDataStoreProvider.get());

          case 14: // androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
          return (T) AppModule_ProvideDataStoreFactory.provideDataStore(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 15: // com.aircast.subtitle.AutoSubtitleManager
          return (T) new AutoSubtitleManager(singletonCImpl.openSubtitlesClientProvider.get(), singletonCImpl.subtitleParserProvider.get(), singletonCImpl.providePreferencesRepositoryProvider.get());

          case 16: // com.aircast.subtitle.OpenSubtitlesClient
          return (T) new OpenSubtitlesClient(singletonCImpl.provideOkHttpClientProvider.get());

          case 17: // com.aircast.subtitle.SubtitleParser
          return (T) new SubtitleParser();

          case 18: // com.aircast.data.discovery.DeviceDiscoveryRepository
          return (T) new DeviceDiscoveryRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule), singletonCImpl.nsdDiscoverySourceProvider.get(), singletonCImpl.ssdpDiscoverySourceProvider.get(), singletonCImpl.airPlayDiscoverySourceProvider.get(), singletonCImpl.providePreferencesRepositoryProvider.get());

          case 19: // com.aircast.data.discovery.NsdDiscoverySource
          return (T) new NsdDiscoverySource(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 20: // com.aircast.data.discovery.AirPlayDiscoverySource
          return (T) new AirPlayDiscoverySource(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 21: // com.aircast.iptv.IptvRepository
          return (T) new IptvRepository(singletonCImpl.m3UFetcherProvider.get(), singletonCImpl.provideOkHttpClientProvider.get(), singletonCImpl.provideIptvPlaylistDaoProvider.get(), singletonCImpl.provideIptvChannelDaoProvider.get(), singletonCImpl.provideEpgProgramDaoProvider.get());

          case 22: // com.aircast.iptv.M3UFetcher
          return (T) new M3UFetcher(singletonCImpl.provideOkHttpClientProvider.get(), ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 23: // com.aircast.data.db.IptvPlaylistDao
          return (T) AppModule_ProvideIptvPlaylistDaoFactory.provideIptvPlaylistDao(singletonCImpl.provideDatabaseProvider.get());

          case 24: // com.aircast.data.db.IptvChannelDao
          return (T) AppModule_ProvideIptvChannelDaoFactory.provideIptvChannelDao(singletonCImpl.provideDatabaseProvider.get());

          case 25: // com.aircast.data.db.EpgProgramDao
          return (T) AppModule_ProvideEpgProgramDaoFactory.provideEpgProgramDao(singletonCImpl.provideDatabaseProvider.get());

          case 26: // com.aircast.localmedia.LocalMediaRepository
          return (T) new LocalMediaRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 27: // com.aircast.localmedia.LocalMediaServer
          return (T) new LocalMediaServer(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 28: // com.aircast.data.auth.AuthRepository
          return (T) new AuthRepository(singletonCImpl.provideCredentialManagerProvider.get(), singletonCImpl.provideDataStoreProvider.get());

          case 29: // androidx.credentials.CredentialManager
          return (T) AuthModule_ProvideCredentialManagerFactory.provideCredentialManager(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 30: // com.aircast.smb.SmbRepository
          return (T) new SmbRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 31: // com.aircast.spotify.SpotifyRepository
          return (T) new SpotifyRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 32: // com.aircast.subtitle.SubtitleRepository
          return (T) new SubtitleRepository(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule), singletonCImpl.subtitleParserProvider.get(), singletonCImpl.subtitleFileServerProvider.get(), singletonCImpl.openSubtitlesClientProvider.get());

          case 33: // com.aircast.subtitle.SubtitleFileServer
          return (T) new SubtitleFileServer(ApplicationContextModule_ProvideContextFactory.provideContext(singletonCImpl.applicationContextModule));

          case 34: // com.aircast.cast.SubtitleChannel
          return (T) new SubtitleChannel();

          default: throw new AssertionError(id);
        }
      }
    }
  }
}
