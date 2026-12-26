package org.opentmf.api.client.hub.helper;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The test classpath without some of its jars. The class loader's parent is the JDK's, so neither
 * the classes of a left-out jar nor their {@code .class} resources can be reached, as in an
 * application that does not have the jar.
 */
public final class IsolatedClasspath implements AutoCloseable {

  private final URLClassLoader classLoader;

  private IsolatedClasspath(URLClassLoader classLoader) {
    this.classLoader = classLoader;
  }

  /** Leaves out the jar of each artifact; fails if one is not on the test classpath. */
  public static IsolatedClasspath without(String... artifactIds) throws MalformedURLException {
    List<File> entries = new ArrayList<>(
        Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
            .map(File::new)
            .toList());
    for (String artifactId : artifactIds) {
      if (!entries.removeIf(entry -> entry.getName().matches(artifactId + "-\\d.*\\.jar"))) {
        throw new IllegalArgumentException(artifactId + " is not on the test classpath");
      }
    }
    List<URL> urls = new ArrayList<>();
    for (File entry : entries) {
      urls.add(entry.toURI().toURL());
    }
    return new IsolatedClasspath(new URLClassLoader(
        urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader()));
  }

  /** Calls a static method of {@link HubApplication} on this classpath. */
  public String[] hubApplication(String method, String... arguments)
      throws ReflectiveOperationException {
    Class<?>[] types = new Class<?>[arguments.length];
    Arrays.fill(types, String.class);
    return (String[]) call(method, types, (Object[]) arguments);
  }

  /** Calls {@link HubApplication#clientBeans} on this classpath. */
  @SuppressWarnings("unchecked")
  public Map<String, String> clientBeans(
      Map<String, Object> properties, Map<String, Object> environment)
      throws ReflectiveOperationException {
    return (Map<String, String>) call(
        "clientBeans", new Class<?>[] {Map.class, Map.class}, properties, environment);
  }

  private Object call(String method, Class<?>[] types, Object... arguments)
      throws ReflectiveOperationException {
    Thread thread = Thread.currentThread();
    ClassLoader before = thread.getContextClassLoader();
    thread.setContextClassLoader(classLoader);
    try {
      return classLoader.loadClass(HubApplication.class.getName())
          .getMethod(method, types)
          .invoke(null, arguments);
    } finally {
      thread.setContextClassLoader(before);
    }
  }

  /** The {@code .class} resource of a type, or null if this classpath does not have it. */
  public URL classResource(String type) {
    return classLoader.getResource(type.replace('.', '/') + ".class");
  }

  @Override
  public void close() throws IOException {
    classLoader.close();
  }
}
