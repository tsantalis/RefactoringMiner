package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.Constants;
import java.util.*;
import javax.annotation.Nullable;

/**
 * Knowledge of the platforms of the languages RM parses, which RM's model does not give: the library types and methods
 * whose calls change a value in place, hand a value to the function they take, write to a log or draw at random. Each
 * language RM parses that is supported has a Platform naming its libraries (for Java the JDK, its logging and its
 * randomized testing libraries); a part a language does not fill is empty, and what needs it is not found in its code.
 * Supporting a language is giving it its platform here.
 */
final class PlatformKnowledge {
  private PlatformKnowledge() {
  }

  /**
   * @param atomicTypes        the types whose value a call of one of the atomic updates changes in place, by qualified
   *                           name
   * @param atomicUpdates      the methods of those types updating the value
   * @param loggingPackages    the packages of the logging libraries, by a segment of the qualified name of a type
   * @param stageTypes         the types of a value completing later (a future), by qualified name
   * @param stageValueMethods  the methods of those types handing the value, once there, to the first parameter of the
   *                           function they take
   * @param randomTestBases    the classes of the randomized testing frameworks whose random() gives the random source of
   *                           a test inheriting them, by qualified name
   * @param randomDrawingTypes the types drawing at random, by qualified name
   * @param randomGenerators   the packages whose classes draw at random, by the prefix of their qualified names
   * @param randomMethod       the method drawing at random, of the test bases and of the random static owners
   * @param randomStaticOwners the classes of the platform whose static random method draws from a shared source, by
   *                           qualified name
   */
  record Platform(Set<String> atomicTypes, Set<String> atomicUpdates, Set<String> loggingPackages, Set<String> stageTypes,
                  Set<String> stageValueMethods, Set<String> randomTestBases, Set<String> randomDrawingTypes,
                  Set<String> randomGenerators, @Nullable String randomMethod, Set<String> randomStaticOwners) {

    boolean isRandomDrawingType(@Nullable String qualified) {
      return qualified != null && (randomDrawingTypes.contains(qualified) || randomGenerators.stream().anyMatch(qualified::startsWith));
    }
  }

  // A platform without a part leaves it empty or null
  private static final class Builder {
    private Set<String> atomicTypes = Set.of();
    private Set<String> atomicUpdates = Set.of();
    private Set<String> loggingPackages = Set.of();
    private Set<String> stageTypes = Set.of();
    private Set<String> stageValueMethods = Set.of();
    private Set<String> randomTestBases = Set.of();
    private Set<String> randomDrawingTypes = Set.of();
    private Set<String> randomGenerators = Set.of();
    private String randomMethod;
    private Set<String> randomStaticOwners = Set.of();

    Builder atomicTypes(String... types) {
      atomicTypes = Set.of(types);
      return this;
    }

    Builder atomicUpdates(String... methods) {
      atomicUpdates = Set.of(methods);
      return this;
    }

    Builder loggingPackages(String... packages) {
      loggingPackages = Set.of(packages);
      return this;
    }

    Builder stageTypes(String... types) {
      stageTypes = Set.of(types);
      return this;
    }

    Builder stageValueMethods(String... methods) {
      stageValueMethods = Set.of(methods);
      return this;
    }

    Builder randomTestBases(String... classes) {
      randomTestBases = Set.of(classes);
      return this;
    }

    Builder randomDrawingTypes(String... types) {
      randomDrawingTypes = Set.of(types);
      return this;
    }

    Builder randomGenerators(String... packages) {
      randomGenerators = Set.of(packages);
      return this;
    }

    Builder randomMethod(String method) {
      randomMethod = method;
      return this;
    }

    Builder randomStaticOwners(String... classes) {
      randomStaticOwners = Set.of(classes);
      return this;
    }

    Platform build() {
      return new Platform(atomicTypes, atomicUpdates, loggingPackages, stageTypes, stageValueMethods, randomTestBases,
              randomDrawingTypes, randomGenerators, randomMethod, randomStaticOwners);
    }
  }

  private static final Platform NONE = new Builder().build();

  private static final Map<Constants, Platform> PLATFORMS = Map.of(
          Constants.JAVA, new Builder()
                  .atomicTypes("java.util.concurrent.atomic.AtomicInteger", "java.util.concurrent.atomic.AtomicLong",
                          "java.util.concurrent.atomic.AtomicBoolean", "java.util.concurrent.atomic.AtomicReference",
                          "java.util.concurrent.atomic.AtomicIntegerArray", "java.util.concurrent.atomic.AtomicLongArray",
                          "java.util.concurrent.atomic.AtomicReferenceArray", "java.util.concurrent.atomic.LongAdder",
                          "java.util.concurrent.atomic.DoubleAdder", "java.util.concurrent.atomic.LongAccumulator",
                          "java.util.concurrent.atomic.DoubleAccumulator")
                  .atomicUpdates("set", "lazySet", "setPlain", "setOpaque", "setRelease", "getAndSet", "compareAndSet",
                          "weakCompareAndSet", "weakCompareAndSetPlain", "weakCompareAndSetVolatile", "weakCompareAndSetAcquire",
                          "weakCompareAndSetRelease", "compareAndExchange", "compareAndExchangeAcquire",
                          "compareAndExchangeRelease", "getAndIncrement", "getAndDecrement", "getAndAdd", "incrementAndGet",
                          "decrementAndGet", "addAndGet", "getAndUpdate", "updateAndGet", "getAndAccumulate", "accumulateAndGet",
                          "add", "increment", "decrement", "reset", "accumulate")
                  // slf4j, log4j, logback, flogger, commons/java.util/jboss logging, and a logging package of a repository,
                  // as netty's io.netty.util.internal.logging
                  .loggingPackages("logging", "slf4j", "log4j", "logback", "flogger")
                  // java.util.concurrent's CompletionStage: exceptionally hands the function the exception instead, thenRun
                  // nothing (stage 5 of the TODO on data and control flow, futures)
                  .stageTypes("java.util.concurrent.CompletableFuture", "java.util.concurrent.CompletionStage")
                  .stageValueMethods("thenApply", "thenApplyAsync", "thenAccept", "thenAcceptAsync", "thenCompose",
                          "thenComposeAsync", "whenComplete", "whenCompleteAsync", "handle", "handleAsync", "thenCombine",
                          "thenCombineAsync")
                  // carrotsearch's randomized testing and Lucene's test framework, whose generators (RandomNumbers,
                  // RandomPicks, RandomStrings) draw from the random source of the test, and the random sources of the JDK
                  .randomTestBases("com.carrotsearch.randomizedtesting.RandomizedTest", "org.apache.lucene.tests.util.LuceneTestCase",
                          "org.apache.lucene.util.LuceneTestCase")
                  .randomDrawingTypes("java.util.Random", "java.util.concurrent.ThreadLocalRandom",
                          "com.carrotsearch.randomizedtesting.RandomizedTest")
                  .randomGenerators("com.carrotsearch.randomizedtesting.generators.")
                  .randomMethod("random")
                  .randomStaticOwners("java.lang.Math")
                  .build());

  static Platform of(Constants language) {
    return PLATFORMS.getOrDefault(language, NONE);
  }
}
