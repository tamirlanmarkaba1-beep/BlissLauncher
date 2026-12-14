package net.kdt.pojavlaunch.mug.core;

import java.io.IOException;

/** Сеть за интерфейсом, чтобы логику Modrinth можно было проверять тестами. */
public interface Fetcher {
    String get(String url) throws IOException;
    String post(String url, String json) throws IOException;
}
