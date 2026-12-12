/*
 * Freeloader - No upload BitTorrent Client
 * Copyright (C) 2022-2026 Jan Syryczyński
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301,
 * USA.
 */

package freeloader;

import junit.framework.TestCase;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * build-exe.bat downloads its own copies of the app's libraries, taking
 * their versions from pom.xml (as V_<artifactId>). This checks that it
 * downloads every library pom.xml lists, with that library's version, and
 * that no download has a version typed into the script, which an update
 * to pom.xml (by hand or by Dependabot) would leave behind.
 */
public class BuildScriptVersionsTest extends TestCase {

  private static final Pattern DEPENDENCY = Pattern.compile(
      "<dependency>[^<]*<groupId>([^<]+)</groupId>[^<]*<artifactId>([^<]+)</artifactId>[^<]*<version>([^<]+)</version>"
          + "([^<]*<scope>([^<]+)</scope>)?");
  private static final Pattern FETCH = Pattern.compile(
      "^call :fetch [^ ]+ ([^ ]+)/([^/ ]+)/([^/ ]+) ", Pattern.MULTILINE);
  private static final Pattern CHECKED = Pattern.compile(
      "^for %%n in [(]([^)]+)[)] do [(]", Pattern.MULTILINE);

  public void testBuildScriptDownloadsEveryLibraryInThePomVersion() throws Exception {
    Set<String> libraries = new HashSet<String>();
    Matcher dependency = DEPENDENCY.matcher(read("pom.xml"));
    while (dependency.find()) {
      if (!"test".equals(dependency.group(5))) {
        libraries.add(dependency.group(2));
      }
    }
    assertFalse("no dependencies found in pom.xml", libraries.isEmpty());

    String script = read("build-exe.bat");
    Map<String, String> downloads = new HashMap<String, String>();
    Matcher fetch = FETCH.matcher(script);
    while (fetch.find()) {
      downloads.put(fetch.group(2), fetch.group(3));
    }
    assertFalse("no downloads found in build-exe.bat", downloads.isEmpty());

    for (String library : libraries) {
      assertEquals(library + " in build-exe.bat", "!V_" + library + "!", downloads.get(library));
    }
    // the JavaFX jars javafx-controls brings along come in its version
    for (Map.Entry<String, String> download : downloads.entrySet()) {
      String library = download.getKey().startsWith("javafx-") ? "javafx-controls" : download.getKey();
      assertTrue(download.getKey() + " is downloaded but isn't in pom.xml", libraries.contains(library));
      assertEquals(download.getKey() + " in build-exe.bat", "!V_" + library + "!", download.getValue());
    }

    // the script stops if pom.xml doesn't give one of the versions
    Matcher checked = CHECKED.matcher(script);
    assertTrue("build-exe.bat doesn't check the versions it read", checked.find());
    Set<String> checkedLibraries = new HashSet<String>();
    for (String name : checked.group(1).trim().split(" +")) {
      checkedLibraries.add(name);
    }
    assertEquals("the libraries build-exe.bat checks", libraries, checkedLibraries);
  }

  private static String read(String file) throws Exception {
    return new String(Files.readAllBytes(Paths.get(file)), StandardCharsets.UTF_8);
  }
}
