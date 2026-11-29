/* ============================================================
   KRGUIweb 实时刷新脚本
   通过 /api/status 获取 JSON，每 5 秒刷新页面数据。
   如果配置中关闭了 api-enabled，本脚本会静默失败，
   页面仍显示服务端渲染的变量，刷新网页即可更新。
   ============================================================ */
(function () {
  "use strict";

  var REFRESH_MS = 5000;
  var playerList = document.getElementById("player-list");
  var playerEmpty = document.getElementById("player-empty");

  function setText(selector, value) {
    var nodes = document.querySelectorAll('[data-live="' + selector + '"]');
    for (var i = 0; i < nodes.length; i++) {
      nodes[i].textContent = value;
    }
  }

  function formatUptime(totalSeconds) {
    var days = Math.floor(totalSeconds / 86400);
    var hours = Math.floor((totalSeconds % 86400) / 3600);
    var minutes = Math.floor((totalSeconds % 3600) / 60);
    var seconds = totalSeconds % 60;
    if (days > 0) return days + "天" + hours + "小时" + minutes + "分" + seconds + "秒";
    if (hours > 0) return hours + "小时" + minutes + "分" + seconds + "秒";
    if (minutes > 0) return minutes + "分" + seconds + "秒";
    return seconds + "秒";
  }

  function renderPlayers(players) {
    if (!playerList) return;
    playerList.innerHTML = "";
    if (!players || players.length === 0) {
      if (playerEmpty) playerEmpty.hidden = false;
      return;
    }
    if (playerEmpty) playerEmpty.hidden = true;
    for (var i = 0; i < players.length; i++) {
      var item = document.createElement("li");
      item.textContent = players[i];
      playerList.appendChild(item);
    }
  }

  function applyStatus(data) {
    if (!data) return;
    setText("online", String(data.online));
    setText("max", String(data.max));
    setText("total", String(data.totalPlayers));
    setText("tps", data.tps === null || data.tps === undefined ? "N/A" : Number(data.tps).toFixed(1));
    setText("memory", String(data.memoryUsedMb));
    setText("memory-max", String(data.memoryMaxMb));
    setText("uptime", formatUptime(data.uptimeSeconds || 0));
    renderPlayers(data.players);
  }

  function fetchStatus() {
    if (!window.fetch) return;
    fetch("/api/status", { headers: { "Accept": "application/json" } })
      .then(function (response) {
        if (!response.ok) throw new Error("HTTP " + response.status);
        return response.json();
      })
      .then(applyStatus)
      .catch(function () {
        // API 关闭或网络异常时静默处理，页面保留服务端渲染的数据
      });
  }

  fetchStatus();
  if (window.setInterval) {
    window.setInterval(fetchStatus, REFRESH_MS);
  }
})();
