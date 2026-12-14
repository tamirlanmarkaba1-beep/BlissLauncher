#!/usr/bin/env python3
"""Накладывает MugLauncher на исходники Amethyst-Android.

Запуск: python3 apply.py <папка amethyst> <папка overlay>
Каждая правка должна найтись ровно один раз, иначе скрипт останавливается.
"""
import pathlib
import shutil
import sys

# Коммит, под который написаны правки.
PINNED = "9423d6054115767b56de7ed0b83ed18fc1eba3c2"

root = pathlib.Path(sys.argv[1])
overlay = pathlib.Path(sys.argv[2])
app = root / "app_pojavlauncher"
main = app / "src/main"
java = main / "java/net/kdt/pojavlaunch"
mcgui = main / "java/com/kdt/mcgui"
res = main / "res"


def sub(path, old, new, count=1):
    text = path.read_text(encoding="utf-8")
    found = text.count(old)
    if found != count:
        sys.exit("apply.py: %s: ожидалось %d, найдено %d:\n%s" % (path, count, found, old))
    path.write_text(text.replace(old, new), encoding="utf-8")


def cut(path, start, end, new):
    """Заменяет кусок от start (включительно) до end (не включая)."""
    text = path.read_text(encoding="utf-8")
    if text.count(start) != 1 or text.count(end) != 1 or text.index(start) > text.index(end):
        sys.exit("apply.py: %s: не найден блок %r ... %r" % (path, start, end))
    a, b = text.index(start), text.index(end)
    path.write_text(text[:a] + new + text[b:], encoding="utf-8")


# 1. Новые файлы: экраны, иконка, шрифты
shutil.copytree(overlay, root, dirs_exist_ok=True)
# старые кнопки движка тоже должны быть в Nunito
shutil.copyfile(res / "font/nunito_bold.ttf", res / "font/noto_sans_bold.ttf")

# 2. Главный экран: боковое меню вместо верхней панели
activity = java / "LauncherActivity.java"
sub(activity, "    private ImageButton mSettingsButton;\n",
    "    private net.kdt.pojavlaunch.mug.ui.NavRail mNavRail;\n")
cut(activity, "        @Override\n        public void onFragmentResumed(",
    "    };\n\n    /* Listener for the back button in settings */",
    """        @Override
        public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
            if (f instanceof net.kdt.pojavlaunch.mug.HomeFragment) mNavRail.select(0);
            else if (f instanceof net.kdt.pojavlaunch.mug.ModsFragment) mNavRail.select(1);
            else if (f instanceof net.kdt.pojavlaunch.mug.ProfileFragment) mNavRail.select(2);
            else if (f instanceof net.kdt.pojavlaunch.mug.SettingsFragment) mNavRail.select(3);
        }
""")
sub(activity, "if(!(fragment instanceof MainMenuFragment)) return false;",
    "if(!(fragment instanceof net.kdt.pojavlaunch.mug.HomeFragment\n"
    "                || fragment instanceof net.kdt.pojavlaunch.mug.ProfileFragment)) return false;")
cut(activity, "    /* Listener for the settings fragment */",
    "    private final ExtraListener<Boolean> mLaunchGameListener",
    """    private void mugNavigate(int index) {
        Class<? extends Fragment> target = index == 1 ? net.kdt.pojavlaunch.mug.ModsFragment.class
                : index == 2 ? net.kdt.pojavlaunch.mug.ProfileFragment.class
                : index == 3 ? net.kdt.pojavlaunch.mug.SettingsFragment.class : null;
        String tag = index == 1 ? net.kdt.pojavlaunch.mug.ModsFragment.TAG
                : index == 2 ? net.kdt.pojavlaunch.mug.ProfileFragment.TAG
                : net.kdt.pojavlaunch.mug.SettingsFragment.TAG;
        Fragment current = getSupportFragmentManager().findFragmentById(mFragmentView.getId());
        if (target != null && target.isInstance(current)) return;
        Tools.backToMainMenu(this);
        if (target != null) Tools.swapFragment(this, target, tag, null);
    }

""")
sub(activity, """    public boolean setFullscreen() {
        return false;
    }""", """    public boolean setFullscreen() {
        return true;
    }""")
sub(activity, '.add(R.id.container_fragment, MainMenuFragment.class, null, "ROOT").commit();',
    '.add(R.id.container_fragment, net.kdt.pojavlaunch.mug.HomeFragment.class, null, "ROOT").commit();')
sub(activity, "mSettingsButton.setOnClickListener(mSettingButtonListener);",
    "mNavRail.setListener(this::mugNavigate);")
sub(activity, "mSettingsButton = findViewById(R.id.setting_button);",
    "mNavRail = findViewById(R.id.mug_nav);")

layout = """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#17201F"
    android:orientation="horizontal">

    <net.kdt.pojavlaunch.mug.ui.NavRail
        android:id="@+id/mug_nav"
        android:layout_width="wrap_content"
        android:layout_height="match_parent" />

    <LinearLayout
        android:layout_width="0dp"
        android:layout_height="match_parent"
        android:layout_weight="1"
        android:orientation="vertical">

        <androidx.fragment.app.FragmentContainerView
            android:id="@+id/container_fragment"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1" />

        <com.kdt.mcgui.ProgressLayout
            android:id="@+id/progress_layout"
            android:layout_width="match_parent"
            android:layout_height="wrap_content" />
    </LinearLayout>

    <!-- аккаунты и фоновый вход остаются в движке, вид рисует вкладка профиля -->
    <com.kdt.mcgui.mcAccountSpinner
        android:id="@+id/account_spinner"
        android:layout_width="1dp"
        android:layout_height="1dp"
        android:visibility="gone" />
</LinearLayout>
"""
for folder in ("layout", "layout-land"):
    (res / folder / "activity_pojav_launcher.xml").write_text(layout, encoding="utf-8")

# 3. Аккаунты
spinner = mcgui / "mcAccountSpinner.java"
sub(spinner, """        // Remove or add the behavior if needed
        setNoAccountBehavior();
""", """        // Remove or add the behavior if needed
        setNoAccountBehavior();

        ExtraCore.setValue("mug_accounts_changed", true);
""")
sub(spinner, """    public void removeCurrentAccount(){""", """    /** Перечитать аккаунты после изменений на вкладке профиля. */
    public void mugReload() {
        if (PojavProfile.getCurrentProfileContent(getContext(), null) == null) {
            List<String> names = PojavProfile.getAllProfilesList();
            if (!names.isEmpty()) PojavProfile.setCurrentProfile(getContext(), names.get(0));
        }
        reloadAccounts(true, 0);
    }

    public void removeCurrentAccount(){""")

sub(java / "fragments/LocalLoginFragment.java",
    "Tools.swapFragment(requireActivity(), MainMenuFragment.class, MainMenuFragment.TAG, null);",
    "Tools.backToMainMenu(requireActivity());", count=2)

# 4. Вход на сервер и папка игры
tools = java / "Tools.java"
sub(tools, "return JSONUtils.insertJSONValueList(splitAndFilterEmpty(mcArguments), varArgMap);",
    "return net.kdt.pojavlaunch.mug.QuickJoin.append(\n"
    "                JSONUtils.insertJSONValueList(splitAndFilterEmpty(mcArguments), varArgMap), versionInfo);")
sub(tools, '"/games/Amethyst"', '"/games/MugLauncher"')
sub(tools, '"games/Amethyst"', '"games/MugLauncher"')

# 5. Кнопки в игре
sub(java / "customcontrols/buttons/ControlInterface.java", """    default void setBackground() {
""", """    default void setBackground() {
        if (net.kdt.pojavlaunch.mug.ui.ControlStyle.apply(getControlView())) return;
""")
sub(java / "customcontrols/buttons/ControlJoystick.java", """    public void setBackground() {
""", """    public void setBackground() {
        if (net.kdt.pojavlaunch.mug.ui.ControlStyle.enabled()) {
            setBorderWidth((int) Tools.dpToPx(2));
            setBorderColor(net.kdt.pojavlaunch.mug.ui.Mug.accent());
            setBackgroundColor(net.kdt.pojavlaunch.mug.ui.ControlStyle.fill());
            return;
        }
""")

button = mcgui / "MineButton.java"
sub(button, "setTypeface(ResourcesCompat.getFont(getContext(), R.font.noto_sans_bold));",
    "setTypeface(net.kdt.pojavlaunch.mug.ui.Mug.bold(getContext()));")
sub(button, "setBackground(ResourcesCompat.getDrawable(getResources(), R.drawable.mine_button_background, null));",
    "setBackground(net.kdt.pojavlaunch.mug.ui.PixelDrawable.pressable(\n"
    "\t\t\t\tgetResources().getColor(R.color.minebutton_color),\n"
    "\t\t\t\tnet.kdt.pojavlaunch.Tools.dpToPx(4)));")

# 6. Цвета и шрифт
colors = res / "values/colors.xml"
for name, old, new in (
        ("minebutton_color", "#9649b8", "#809493"),
        ("background_app", "#181818", "#17201F"),
        ("background_overlay", "#464646", "#3A4647"),
        ("background_status_bar", "#242424", "#2C3637"),
        ("background_bottom_bar", "#232323", "#2C3637"),
        ("primary_text", "#FFFFFF", "#DBE5E4"),
        ("secondary_text", "#B2B2B2", "#8FA3A2")):
    sub(colors, '<color name="%s">%s</color>' % (name, old), '<color name="%s">%s</color>' % (name, new))

theme = """<item name="preferenceTheme">@style/PreferenceThemeOverlay.v14.Material</item>
        <item name="android:fontFamily" tools:targetApi="26">@font/nunito_regular</item>
        <item name="fontFamily">@font/nunito_regular</item>
        <item name="colorPrimary">#809493</item>
        <item name="colorAccent">#C7EAE6</item>
        <item name="android:colorBackground">@color/background_app</item>
        <item name="colorBackgroundFloating">@color/background_status_bar</item>"""
for folder in ("values", "values-land"):
    styles = res / folder / "styles.xml"
    sub(styles, "<resources>", '<resources xmlns:tools="http://schemas.android.com/tools">')
    sub(styles, '<item name="preferenceTheme">@style/PreferenceThemeOverlay.v14.Material</item>', theme)

# 7. Первая сборка
profile = java / "value/launcherprofiles/MinecraftProfile.java"
sub(profile, '''defaultProfile.name = "Default";
		defaultProfile.lastVersionId = "1.7.10";''', '''defaultProfile.name = "Ванилла";
		defaultProfile.lastVersionId = LATEST_RELEASE;''')

# 8. Только горизонтальный экран, как на макете
sub(main / "AndroidManifest.xml", '''            android:name=".LauncherActivity"
''', '''            android:name=".LauncherActivity"
            android:screenOrientation="sensorLandscape"
''')

# 9. Своё имя и свой пакет, чтобы не мешать установленному Amethyst
gradle = app / "build.gradle"
sub(gradle, 'applicationId "org.angelauramc.amethyst"', 'applicationId "app.muglauncher"')
sub(gradle, "applicationIdSuffix '.debug'\n", "")
sub(gradle, 'versionName getVersionName()', 'versionName "1.0"')
sub(gradle, '"Amethyst (Debug)"', '"MugLauncher"', count=2)
sub(gradle, "'org.angelauramc.amethyst.debug'", "'app.muglauncher'")
sub(gradle, "'org.angelauramc.amethyst.scoped.gamefolder.debug'", "'app.muglauncher.scoped.gamefolder'")
sub(gradle, "'org.angelauramc.amethyst.scoped.controlfolder.debug'", "'app.muglauncher.scoped.controlfolder'")

print("MugLauncher наложен на", root)
