package com.aircast.queue;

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
public final class QueueViewModel_Factory implements Factory<QueueViewModel> {
  private final Provider<QueueRepository> queueRepositoryProvider;

  public QueueViewModel_Factory(Provider<QueueRepository> queueRepositoryProvider) {
    this.queueRepositoryProvider = queueRepositoryProvider;
  }

  @Override
  public QueueViewModel get() {
    return newInstance(queueRepositoryProvider.get());
  }

  public static QueueViewModel_Factory create(Provider<QueueRepository> queueRepositoryProvider) {
    return new QueueViewModel_Factory(queueRepositoryProvider);
  }

  public static QueueViewModel newInstance(QueueRepository queueRepository) {
    return new QueueViewModel(queueRepository);
  }
}
