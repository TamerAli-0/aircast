package com.aircast.ui.browser;

import com.aircast.data.db.BookmarkDao;
import com.aircast.data.db.HistoryDao;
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
public final class BrowserViewModel_Factory implements Factory<BrowserViewModel> {
  private final Provider<HistoryDao> historyDaoProvider;

  private final Provider<BookmarkDao> bookmarkDaoProvider;

  public BrowserViewModel_Factory(Provider<HistoryDao> historyDaoProvider,
      Provider<BookmarkDao> bookmarkDaoProvider) {
    this.historyDaoProvider = historyDaoProvider;
    this.bookmarkDaoProvider = bookmarkDaoProvider;
  }

  @Override
  public BrowserViewModel get() {
    return newInstance(historyDaoProvider.get(), bookmarkDaoProvider.get());
  }

  public static BrowserViewModel_Factory create(Provider<HistoryDao> historyDaoProvider,
      Provider<BookmarkDao> bookmarkDaoProvider) {
    return new BrowserViewModel_Factory(historyDaoProvider, bookmarkDaoProvider);
  }

  public static BrowserViewModel newInstance(HistoryDao historyDao, BookmarkDao bookmarkDao) {
    return new BrowserViewModel(historyDao, bookmarkDao);
  }
}
