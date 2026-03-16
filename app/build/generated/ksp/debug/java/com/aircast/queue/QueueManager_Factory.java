package com.aircast.queue;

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
public final class QueueManager_Factory implements Factory<QueueManager> {
  private final Provider<QueueRepository> queueRepositoryProvider;

  public QueueManager_Factory(Provider<QueueRepository> queueRepositoryProvider) {
    this.queueRepositoryProvider = queueRepositoryProvider;
  }

  @Override
  public QueueManager get() {
    return newInstance(queueRepositoryProvider.get());
  }

  public static QueueManager_Factory create(Provider<QueueRepository> queueRepositoryProvider) {
    return new QueueManager_Factory(queueRepositoryProvider);
  }

  public static QueueManager newInstance(QueueRepository queueRepository) {
    return new QueueManager(queueRepository);
  }
}
