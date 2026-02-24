# Курсовая работа

В рамках курсовой работы была реализована база данных на основе LSM дерева на языке Java.

API:
* `put(key, value)`
* `get(key) -> value | null`
* `delete(key)`
* `compact()`

Ключевые особенности:
* Пары ключ-значения попадают в memtable в оперативной памяти, после достижения лимита кодируются в блоки 4Kb и пишутся на диск в SST файлах.
* Последовательные N записей с одинаковыми префиксами ключа хранят только уникальную часть ключа. (Restart Points в leveldb)
* Для упрощения, все sst хранятся только на одном уровне, и компактификация явная при вызове метода `compact()`.


Не реализовано:
* `range(left, rigth)` метод для получения диапазона пар ключ значения и итерации по ним.
* `putBatch((key, value)...)` для batch операций
* Cжатие блоков данных в sst
* Фильтры Блума
* Настоящий compaction


Структура:
```
Root project 'course-work-lsmdb'
+--- Project ':grpc-api'        # shared generated grpc files
+--- Project ':client'          # grpc client
+--- Project ':lsmdb'           # embeddable kv storage library
\--- Project ':server'          # kv storage grpc server
```

## lsmdb
Библиотека на языке Java реализующая key value хранилище


Сборка:
```bash
./gradlew lsmdb:build
./gradlew lsmdb:test
```



Использование:
```java
package org.example.app;

import java.nio.file.Paths;
import org.itmo.lsmdb.LsmConfig;
import org.itmo.lsmdb.LsmDb;
import org.itmo.lsmdb.impl.LsmDbImpl;


public class App {

    public static void main(String[] args) {
        var lsmDir = Paths.get("/tmp/lsmdb");

        LsmConfig config = LsmConfig.builder()
                .dataDir(lsmDir)
                .build();
        try (LsmDb db = new LsmDbImpl(config)) {
            db.put("Hello".getBytes(), "world".getBytes());
            db.put("Hello2".getBytes(), "world2".getBytes());

            var value =  db.get("Hello2".getBytes());
            System.out.println("Get from kv: " + new String(value));

            db.delete("Hello2".getBytes());

            db.compact();
        }

    }
```


## server

```bash
gradle server:run --args="-d /tmp/lsmdb -p 50051"
```

## client

```bash
gradle client:run --args="localhost:50051"
```
