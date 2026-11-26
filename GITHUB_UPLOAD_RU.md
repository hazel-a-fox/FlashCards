# FlashCards — передача проекта на GitHub

Этот вариант нужен, если удобнее получить APK на серверах GitHub, не устанавливая Android Studio.

1. Распакуйте ZIP проекта на компьютере.
2. Установите GitHub Desktop: https://desktop.github.com/
3. В GitHub Desktop выберите **File → New repository** и назовите репозиторий `FlashCards`.
4. Скопируйте содержимое распакованной папки `FlashCards` в папку нового репозитория, созданную GitHub Desktop.
5. В GitHub Desktop создайте commit и нажмите **Publish repository**. Репозиторий можно сделать Private.
6. Откройте репозиторий на GitHub → **Actions**. Workflow **Android build** должен запуститься автоматически после публикации.
7. Дождитесь зелёного статуса **Success**. Откройте запуск workflow и скачайте `FlashCards-debug-apk` в разделе **Artifacts**.
8. Распакуйте скачанный ZIP. Внутри находится `app-debug.apk`.

Если workflow завершился красным статусом **Failure**, APK не будет создан. Откройте упавший шаг и сохраните лог ошибки — он нужен для исправления.

Успешный workflow подтверждает компиляцию и прохождение имеющихся JVM unit-тестов. Он не заменяет проверку приложения на реальном телефоне.
