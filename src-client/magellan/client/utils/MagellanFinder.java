/*
 *  Copyright (C) 2000-2004 Roger Butenuth, Andreas Gampe,
 *                          Stefan Goetz, Sebastian Pappert,
 *                          Klaas Prause, Enno Rehling,
 *                          Sebastian Tusk, Ulrich Kuester,
 *                          Ilja Pavkovic
 *
 * This file is part of the Eressea Java Code Base, see the
 * file LICENSING for the licensing information applying to
 * this file.
 *
 */

package magellan.client.utils;

import java.io.File;
import java.io.IOException;
import java.util.StringTokenizer;
import java.util.zip.ZipFile;

import magellan.client.Client;
import magellan.library.utils.logging.Logger;

/**
 * Small class for start-up help. Two search functions: The Magellan directory and the settings
 * file.
 *
 * @author Andreas
 * @version 1.0
 */
public class MagellanFinder {
  private static final Logger log = Logger.getInstance(MagellanFinder.class);

  /**
   * Name of the settings directory below the platform's application data directory (e.g.
   * <code>%APPDATA%\Magellan-EE</code>). It deliberately differs from the one of the original Magellan 2
   * ("Magellan"), so both programs can be installed side by side without sharing or overwriting each other's
   * settings.
   */
  private static final String APPDATA_DIR_NAME = "Magellan-EE";

  /**
   * Name of the hidden settings directory in the user's home directory, used if there is no application data directory
   * (the original Magellan 2 uses ".magellan").
   */
  private static final String HOME_DIR_NAME = ".magellan-ee";

  /** Name of the settings directory of the original Magellan 2 below the application data directory. */
  private static final String MAGELLAN2_APPDATA_DIR_NAME = "Magellan";

  /** Name of the hidden settings directory of the original Magellan 2 in the user's home directory. */
  private static final String MAGELLAN2_HOME_DIR_NAME = ".magellan";

  /**
   * Tries to create/read the settings file in <code>settDir</code> (first), the application data
   * directory (second, see {@link #getAppDataDirectory()}), <code>magDirectory</code> (third) or the
   * current directory (last). The first valid location is returned.
   * <p>
   * Unlike the original Magellan 2, the user's home directory itself is not searched, because
   * that is where Magellan 2 may keep its <code>magellan.ini</code>; this program must never pick up or modify
   * the settings of Magellan 2.
   * </p>
   *
   * @param magDirectory The magellan resource directory
   * @param settDir <code>null</code> or the magellan settings directory
   * @return The directory where the configuration files reside.
   */
  public static File findSettingsDirectory(File magDirectory, File settDir) {
    MagellanFinder.log.info("Searching for Magellan configuration:");
    if (settDir != null) {
      // explicit directory set: overrides defaults
      if (hasOrCreateSettings(settDir)) {
        MagellanFinder.log.info("Using directory '" + settDir.getAbsolutePath() + "'.");
        return settDir;
      } else {
        MagellanFinder.log.error("Cannot find or create settings file.");
        return null;
      }
    }
    File[] candidates =
        new File[] { getAppDataDirectory(), magDirectory, new File(".") };
    File settFileDir = null;
    for (File dir : candidates) {
      if (dir != null && hasSettings(dir)) {
        settFileDir = dir;
        break;
      }
    }

    if (settFileDir != null) {
      MagellanFinder.log.info("Using directory '" + settFileDir.getAbsolutePath() + "'.");
    } else {
      for (File dir : candidates) {
        if (dir != null && hasOrCreateSettings(dir)) {
          settFileDir = dir;
          break;
        }
      }
      if (settFileDir != null) {
        MagellanFinder.log.info("Creating settings in " + settFileDir.getAbsolutePath());
      } else {
        MagellanFinder.log.error("Cannot create settings file.");
      }
    }

    return settFileDir;
  }

  /**
   * Returns the directory for the settings of this program in the platform's application data directory. The name
   * differs from the one used by the original Magellan 2, see {@link #APPDATA_DIR_NAME}. In particular, the settings of
   * Magellan 2 are never moved or modified; they can be taken over at the first start or in the profile dialog, see
   * {@link #findMagellan2SettingsDirectory(File)}.
   */
  public static File getAppDataDirectory() {
    return getAppDataDirectory(APPDATA_DIR_NAME, HOME_DIR_NAME);
  }

  /**
   * Returns the settings directory below the platform's application data directory.
   *
   * @param appDataName Name of the directory below the application data directory
   * @param homeName Name of the (hidden) directory in the user's home directory, used if there is no application data
   *          directory
   */
  private static File getAppDataDirectory(String appDataName, String homeName) {
    String os = System.getProperty("os.name");
    if (os != null) {
      os = os.toUpperCase();
      String dir;
      if (os.contains("WIN")) {
        dir = System.getenv("APPDATA");
      } else if (os.contains("MAC")) {
        dir = System.getProperty("user.home") + "/Library/Application Support";
      } else if (os.contains("LINUX")) {
        dir = System.getenv("XDG_DATA_HOME");
        if (dir == null) {
          dir = System.getProperty("user.home");
          File config = new File(new File(dir, ".local"), "share");
          if (config.isDirectory() && config.canWrite()) {
            dir = config.getAbsolutePath();
          }
        }
      } else {
        dir = System.getProperty("user.home");
      }
      if (dir != null && new File(dir).exists())
        if (os.contains("WIN") || os.contains("MAC") || (os.contains("LINUX") && !dir.equals(System.getProperty(
            "user.home"))))
          return new File(dir, appDataName);
        else
          return new File(dir, homeName);
    }
    return new File(System.getProperty("user.home"), homeName);
  }

  /**
   * Searches the settings directory of the original Magellan 2, in the order Magellan 2 used: the application data
   * directory (<code>Magellan</code>), the older hidden directories <code>.magellan</code> and <code>.magellan2</code>
   * in the user's home directory and the home directory itself (very old versions kept their <code>magellan.ini</code>
   * there). The directory is only read, never modified.
   *
   * @param ownSettingsDir The settings directory of this program, which is never returned; may be <code>null</code>
   * @return The first directory containing a <code>profiles.ini</code> or <code>magellan.ini</code>, or
   *         <code>null</code> if Magellan 2 settings cannot be found
   */
  public static File findMagellan2SettingsDirectory(File ownSettingsDir) {
    File home = new File(System.getProperty("user.home"));
    File[] candidates = new File[] { getAppDataDirectory(MAGELLAN2_APPDATA_DIR_NAME, MAGELLAN2_HOME_DIR_NAME),
        new File(home, MAGELLAN2_HOME_DIR_NAME), new File(home, ".magellan2"), home };
    for (File dir : candidates) {
      if (dir != null && dir.isDirectory() && !isSameDirectory(dir, ownSettingsDir) && hasReadableSettings(dir)) {
        MagellanFinder.log.info("Found Magellan 2 settings in " + dir.getAbsolutePath());
        return dir;
      }
    }
    return null;
  }

  private static boolean hasReadableSettings(File dir) {
    File iniFile = new File(dir, ProfileManager.INIFILE);
    File legacyFile = new File(dir, Client.SETTINGS_FILENAME);
    return (iniFile.isFile() && iniFile.canRead() && iniFile.length() > 0)
        || (legacyFile.isFile() && legacyFile.canRead() && legacyFile.length() > 0);
  }

  private static boolean isSameDirectory(File dir, File other) {
    if (other == null)
      return false;
    try {
      return dir.getCanonicalFile().equals(other.getCanonicalFile());
    } catch (IOException e) {
      return dir.getAbsoluteFile().equals(other.getAbsoluteFile());
    }
  }

  private static boolean hasOrCreateSettings(File dir) {
    File oFile = new File(dir, ProfileManager.INIFILE);
    if (!dir.exists()) {
      dir.mkdir();
    }
    if (!dir.canWrite() && !dir.setWritable(true))
      return false;

    if (oFile.exists()) {
      if (oFile.length() == 0) {
        if (!oFile.delete())
          return false;
      } else if (!oFile.canWrite() && !oFile.setWritable(true))
        return false;

      return true;
    }
    try {
      if (oFile.createNewFile()) {
        oFile.delete();
        return true;
      } else
        return false;
    } catch (IOException e) {
      return false;
    }

  }

  /**
   * Tries to find either magellan.ini or profiles.ini in settFileDir
   *
   * @param settFileDir
   * @return <code>true</code> if one of the ini files was found
   */
  private static boolean hasSettings(File settFileDir) {
    File magFile = new File(settFileDir, Client.SETTINGS_FILENAME);

    StringBuffer msg = new StringBuffer();

    if (!settFileDir.exists() || !settFileDir.canWrite() || !magFile.exists()) {
      magFile = new File(settFileDir, ProfileManager.INIFILE);
      if (!settFileDir.exists() || !settFileDir.canWrite() || !magFile.exists()) {
        msg.append(magFile).append("... not found.");
        MagellanFinder.log.info(msg);
        return false;
      } else {
        msg.append(magFile).append("... found.");
        MagellanFinder.log.info(msg);
        return true;
      }
    } else {
      msg.append(magFile).append("... found.");
      MagellanFinder.log.info(msg);
      return true;
    }

  }

  /**
   * Searches for Magellan. This method scans the CLASSPATH and searches for JARs containing
   * "magellan.client.Client" or corresponding directory structures.
   */
  public static File findMagellanDirectory() {
    String classPath = System.getProperty("java.class.path", ".");
    StringTokenizer st = new StringTokenizer(classPath, File.pathSeparator);

    while (st.hasMoreTokens()) {
      String path = st.nextToken();

      // search for a jar
      try {
        if (path.endsWith(".jar") && MagellanFinder.checkJar(path)) {
          File file = new File(MagellanFinder.extractDir(path));
          MagellanFinder.log.info("Magellan directory: " + file.getAbsolutePath() + "(found JAR)");

          return file;
        } else {
          File file = new File(path);

          if (!file.isDirectory()) {
            file = file.getParentFile();
          }

          if (file.isDirectory()) {
            File list[] = file.listFiles();

            if (list.length > 0) {
              for (File element : list) {
                if (MagellanFinder.checkJar(element)) {
                  MagellanFinder.log.info("Magellan directory: " + file.getAbsolutePath()
                      + "(found JAR)");

                  return file;
                }
              }
            }
          }
        }
      } catch (Exception exc) {
        // try something else
      }

      // search for the class
      try {
        File file = new File(path);

        if (!file.isDirectory()) {
          file = file.getParentFile();
        }

        File dir = new File(file, "magellan");

        if (dir.isDirectory()) {
          dir = new File(dir, "client");

          if (dir.isDirectory()) {
            String list[] = dir.list();

            if (list.length > 0) {
              for (String element : list) {
                if (element.equals("Client.class")) {
                  MagellanFinder.log.info("Magellan directory: " + file.getAbsolutePath()
                      + "(found magellan.client.Client class)");

                  return file;
                }
              }
            }
          }
        }
      } catch (Exception exc2) {
        // try something else
      }
    }

    MagellanFinder.log.info("Magellan directory: " + new File(".").getAbsolutePath()
        + "(found JAR)");
    return new File(".");
  }

  /**
   * Extracts the directory out of the given file. If any error occurs, the current directory(".")
   * is returned.
   */
  protected static String extractDir(String file) {
    try {
      File f = new File(file);

      if (!f.isDirectory()) {
        f = f.getParentFile();
      }

      return f.toString();
    } catch (Exception exc) {
      // try something else
    }

    try {
      return new File(".").getAbsoluteFile().toString();
    } catch (Exception exc2) {
      // try something else
    }

    return ".";
  }

  /**
   * Checks if the given file is a zip and contains a "magellan/client/Client.class". These are the
   * conditions for the file to be a valid magellan Java Archive (JAR).
   */
  protected static boolean checkJar(String file) {
    return MagellanFinder.checkJar(new File(file));
  }

  /**
   * Checks if the given file is a zip and contains a "magellan/client/Client.class". These are the
   * conditions for the file to be a valid magellan Java Archive (JAR).
   */
  protected static boolean checkJar(File file) {
    try {
      ZipFile zipped = new ZipFile(file);

      if (zipped.getInputStream(zipped.getEntry("magellan/client/Client.class")) != null) {
        zipped.close();

        return true;
      }

      zipped.close();
    } catch (Exception inner) {
      // harmless
    }

    return false;
  }
}
