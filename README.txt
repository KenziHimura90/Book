КНИЖНАЯ ПОЛКА - сборка APK через GitHub (с телефона, без терминала)

Загрузи в КОРЕНЬ репозитория: package.json, capacitor.config.json, prep.js, MainActivity.java, debug.p12
В папку www: index.html
Файл сборки: .github/workflows/main.yml (или build.yml) = содержимое build.yml.txt
Actions - Build APK - Run workflow. APK: Artifacts - book-shelf-apk.

signing.gradle (в корень репозитория) подключает debug.p12 и задаёт растущий номер версии.
debug.p12 - постоянный ключ подписи. Благодаря ему новые сборки ставятся ПОВЕРХ старых без потери книг.
Первый раз после перехода на этот ключ нужно удалить старое приложение (прогресс и книги пропадут, файлы книг останутся на телефоне).

Откат: rollback/index_before_update.html - прежняя версия читалки (положить в www/index.html).
Форматы: EPUB, FB2, DOCX, TXT, PDF (с текстом). Опциональные части (PDF, резервная копия, иконки, подпись) не ломают сборку, если не сработали.
