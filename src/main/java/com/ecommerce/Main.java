package com.ecommerce;

import java.io.File;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.apache.catalina.WebResourceRoot;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;

import com.ecommerce.common.config.AppConfig;

public class Main {
    public static void main(String[] args) throws Exception {
        int port = AppConfig.getInt("PORT", 8081);

        Tomcat tomcat = new Tomcat();
        tomcat.setPort(port);
        tomcat.getConnector();

        File webappDir = resolveWebappDir();
        StandardContext _context = (StandardContext) tomcat.addWebapp("", webappDir.getAbsolutePath());
        _context.setParentClassLoader(Main.class.getClassLoader());
        _context.setDelegate(true);

        // Scan only com.ecommerce classes inside the JAR for @WebServlet, @WebFilter, and @WebListener
        File location = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        File classesDir = location.isFile() ? extractClasses(location) : location;
        WebResourceRoot resources = new StandardRoot(_context);
        resources.addPreResources(new DirResourceSet(
                resources, "/WEB-INF/classes", classesDir.getAbsolutePath(), "/"));
        _context.setResources(resources);

        tomcat.start();
        System.out.println("Server started on http://localhost:" + port);
        tomcat.getServer().await();
    }

    private static File resolveWebappDir() throws Exception {
        File localWebapp = new File("src/main/webapp");
        if (localWebapp.exists()) {
            return localWebapp;
        }

        // Extract /webapp from inside the JAR into a temp directory
        Path tempWebapp = Files.createTempDirectory("ecommerce-webapp");
        tempWebapp.toFile().deleteOnExit();

        URL url = Main.class.getClassLoader().getResource("webapp");
        if (url != null && "jar".equals(url.getProtocol())) {
            JarURLConnection _connection = (JarURLConnection) url.openConnection();
            try (JarFile jar = _connection.getJarFile()) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    if (entry.getName().startsWith("webapp/") && !entry.isDirectory()) {
                        String relPath = entry.getName().substring("webapp/".length());
                        Path target = tempWebapp.resolve(relPath);
                        Files.createDirectories(target.getParent());
                        try (InputStream in = jar.getInputStream(entry)) {
                            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
            }
        }
        return tempWebapp.toFile();
    }

    /** Unpacks com/ecommerce from the JAR so Tomcat can find the servlets, filters and listeners. */
    private static File extractClasses(File jarFile) throws Exception {
        Path dir = Files.createTempDirectory("ecommerce-classes");
        try (JarFile jar = new JarFile(jarFile)) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.getName().startsWith("com/ecommerce/") && !entry.isDirectory()) {
                    Path target = dir.resolve(entry.getName());
                    Files.createDirectories(target.getParent());
                    try (InputStream in = jar.getInputStream(entry)) {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
        return dir.toFile();
    }
}
