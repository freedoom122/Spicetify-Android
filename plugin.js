// Example for the repository installer
Spicetify.setAccent("#8be9fd");
Spicetify.Player.addEventListener("songchange", () => {
  Spicetify.showNotification(Spicetify.Player.data.item.name);
});
