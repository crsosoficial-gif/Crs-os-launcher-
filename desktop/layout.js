// Escritorio CRS OS: barra flotante dividida en tres islas.
var all = desktops();
for (var i = 0; i < all.length; i++) {
    all[i].wallpaperPlugin = "org.kde.image";
    all[i].currentConfigGroup = ["Wallpaper", "org.kde.image", "General"];
    all[i].writeConfig("Image", "file:///usr/share/wallpapers/crsos.png");
}

function island(alignment) {
    var p = new Panel;
    p.location = "bottom";
    p.height = 52;
    p.alignment = alignment;
    p.lengthMode = "fit";
    p.floating = true;
    return p;
}

var start = island("left").addWidget("org.kde.plasma.kickoff");
start.currentConfigGroup = ["General"];
start.writeConfig("icon", "crs-os");

var tasks = island("center").addWidget("org.kde.plasma.icontasks");
tasks.currentConfigGroup = ["General"];
tasks.writeConfig("launchers", [
    "applications:org.kde.dolphin.desktop",
    "applications:firefox-esr.desktop",
    "applications:org.kde.konsole.desktop",
    "applications:org.kde.discover.desktop",
    "applications:systemsettings.desktop"
]);

var right = island("right");
right.addWidget("org.kde.plasma.systemtray");
right.addWidget("org.kde.plasma.digitalclock");
