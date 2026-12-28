Spicetify.Player.addEventListener("songchange", () => {
  const song = Spicetify.Player.data.item;
  Spicetify.showNotification(song.name + " · " + song.artists[0].name);
});
