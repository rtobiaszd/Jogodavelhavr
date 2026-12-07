// VRUIManager.cs — UI em VR (canvas em world space, texto em pt-BR).
// Tudo é criado em código para não depender de prefabs de UI.
// Telas: menu principal (modos), placar + status, tela LAN (criar / procurar
// / entrar por IP) e aviso de desconexão.
using System;
using System.Collections.Generic;
using UnityEngine;
using UnityEngine.UI;

namespace RTZD.JogoDaVelha
{
    public class VRUIManager : MonoBehaviour
    {
        public event Action<GameMode> OnModeSelected;
        public event Action OnRestartRequested;
        public event Action OnResetScoreRequested;
        public event Action OnCreateLanRoomRequested;
        public event Action OnRefreshLanRoomsRequested;
        public event Action<string> OnJoinLanRoomRequested; // IP ou nome da sala
        public event Action OnLeaveLanRequested;

        Text statusText, scoreText, lanInfoText;
        GameObject menuPanel, lanPanel, gamePanel;
        Transform lanListContent;
        InputField ipInput;

        void Awake() => BuildUI();

        void BuildUI()
        {
            var canvasObj = new GameObject("VRCanvas");
            canvasObj.transform.SetParent(transform, false);
            canvasObj.transform.localPosition = new Vector3(0f, 1.55f, 1.35f);
            var canvas = canvasObj.AddComponent<Canvas>();
            canvas.renderMode = RenderMode.WorldSpace;
            canvasObj.AddComponent<CanvasScaler>();
            canvasObj.AddComponent<GraphicRaycaster>();
            var rect = canvasObj.GetComponent<RectTransform>();
            rect.sizeDelta = new Vector2(1.6f, 0.9f);

            gamePanel = Panel(canvasObj.transform, "GamePanel", new Vector2(0f, 0.28f));
            statusText = Label(gamePanel.transform, "Status", "Bem-vindo!", 28, new Vector2(0f, 0.18f));
            scoreText = Label(gamePanel.transform, "Score", "X 0  •  0 O  •  Empates 0", 22, new Vector2(0f, -0.05f));
            Button(gamePanel.transform, "Nova rodada", new Vector2(-0.45f, -0.28f),
                () => OnRestartRequested?.Invoke());
            Button(gamePanel.transform, "Zerar placar", new Vector2(0.45f, -0.28f),
                () => OnResetScoreRequested?.Invoke());

            menuPanel = Panel(canvasObj.transform, "MenuPanel", new Vector2(0f, -0.22f));
            Button(menuPanel.transform, "vs IA Fácil", new Vector2(-0.55f, 0f),
                () => OnModeSelected?.Invoke(GameMode.SoloVsAiEasy));
            Button(menuPanel.transform, "vs IA Médio", new Vector2(0f, 0f),
                () => OnModeSelected?.Invoke(GameMode.SoloVsAiMedium));
            Button(menuPanel.transform, "2 Jogadores", new Vector2(0.55f, 0f),
                () => OnModeSelected?.Invoke(GameMode.LocalTwoPlayer));
            Button(menuPanel.transform, "Multiplayer LAN", new Vector2(0f, -0.22f),
                () => ShowLanPanel(true));

            lanPanel = Panel(canvasObj.transform, "LanPanel", new Vector2(0f, -0.22f));
            lanPanel.SetActive(false);
            lanInfoText = Label(lanPanel.transform, "LanInfo",
                "LAN: mesmo Wi-Fi, sem servidor externo.", 20, new Vector2(0f, 0.18f));
            Button(lanPanel.transform, "Criar Sala (Host)", new Vector2(-0.45f, -0.02f),
                () => OnCreateLanRoomRequested?.Invoke());
            Button(lanPanel.transform, "Procurar Salas", new Vector2(0.45f, -0.02f),
                () => OnRefreshLanRoomsRequested?.Invoke());
            ipInput = InputField(lanPanel.transform, "IP do host (ex.: 192.168.1.10)",
                new Vector2(0f, -0.20f));
            Button(lanPanel.transform, "Entrar por IP", new Vector2(-0.45f, -0.36f),
                () => OnJoinLanRoomRequested?.Invoke(ipInput.text.Trim()));
            Button(lanPanel.transform, "Voltar", new Vector2(0.45f, -0.36f),
                () => ShowLanPanel(false));
        }

        GameObject Panel(Transform parent, string name, Vector2 pos)
        {
            var go = new GameObject(name);
            go.transform.SetParent(parent, false);
            var rt = go.AddComponent<RectTransform>();
            rt.anchoredPosition = pos;
            rt.sizeDelta = new Vector2(1.5f, 0.55f);
            var img = go.AddComponent<Image>();
            img.color = new Color(0f, 0f, 0f, 0.45f);
            return go;
        }

        Text Label(Transform parent, string name, string text, int size, Vector2 pos)
        {
            var go = new GameObject(name);
            go.transform.SetParent(parent, false);
            var rt = go.AddComponent<RectTransform>();
            rt.anchoredPosition = pos;
            rt.sizeDelta = new Vector2(1.4f, 0.25f);
            var t = go.AddComponent<Text>();
            t.text = text;
            t.font = Resources.GetBuiltinResource<Font>("Arial.ttf");
            t.fontSize = size;
            t.alignment = TextAnchor.MiddleCenter;
            t.color = Color.white;
            return t;
        }

        void Button(Transform parent, string label, Vector2 pos, Action onClick)
        {
            var go = new GameObject("Btn_" + label);
            go.transform.SetParent(parent, false);
            var rt = go.AddComponent<RectTransform>();
            rt.anchoredPosition = pos;
            rt.sizeDelta = new Vector2(0.42f, 0.14f);
            var img = go.AddComponent<Image>();
            img.color = new Color(0.15f, 0.45f, 0.75f);
            var btn = go.AddComponent<Button>();
            btn.onClick.AddListener(() => onClick?.Invoke());
            var txt = new GameObject("Text");
            txt.transform.SetParent(go.transform, false);
            var trt = txt.AddComponent<RectTransform>();
            trt.sizeDelta = new Vector2(0.42f, 0.14f);
            var t = txt.AddComponent<Text>();
            t.text = label;
            t.font = Resources.GetBuiltinResource<Font>("Arial.ttf");
            t.fontSize = 20;
            t.alignment = TextAnchor.MiddleCenter;
            t.color = Color.white;
        }

        InputField InputField(Transform parent, string placeholder, Vector2 pos)
        {
            var go = new GameObject("IpInput");
            go.transform.SetParent(parent, false);
            var rt = go.AddComponent<RectTransform>();
            rt.anchoredPosition = pos;
            rt.sizeDelta = new Vector2(0.9f, 0.12f);
            var img = go.AddComponent<Image>();
            img.color = new Color(1f, 1f, 1f, 0.9f);
            var field = go.AddComponent<InputField>();
            var txt = new GameObject("Text");
            txt.transform.SetParent(go.transform, false);
            txt.AddComponent<RectTransform>().sizeDelta = new Vector2(0.9f, 0.12f);
            var t = txt.AddComponent<Text>();
            t.font = Resources.GetBuiltinResource<Font>("Arial.ttf");
            t.fontSize = 20;
            t.color = Color.black;
            field.textComponent = t;
            var ph = new GameObject("Placeholder");
            ph.transform.SetParent(go.transform, false);
            ph.AddComponent<RectTransform>().sizeDelta = new Vector2(0.9f, 0.12f);
            var pt = ph.AddComponent<Text>();
            pt.text = placeholder;
            pt.font = Resources.GetBuiltinResource<Font>("Arial.ttf");
            pt.fontSize = 18;
            pt.color = new Color(0.4f, 0.4f, 0.4f);
            field.placeholder = pt;
            return field;
        }

        public void ShowStatus(string text) { if (statusText) statusText.text = text; }
        public void UpdateScore(int x, int o, int draws)
        {
            if (scoreText) scoreText.text = $"X {x}  •  {o} O  •  Empates {draws}";
        }
        public void ShowLanPanel(bool show)
        {
            lanPanel.SetActive(show);
            menuPanel.SetActive(!show);
        }
        public void ShowLanInfo(string text) { if (lanInfoText) lanInfoText.text = text; }

        /// <summary>Lista as salas encontradas na LAN (nome/IP). Toque entra na sala.</summary>
        public void ShowDiscoveredRooms(List<string> rooms)
        {
            if (lanListContent == null)
            {
                var go = new GameObject("RoomList");
                go.transform.SetParent(lanPanel.transform, false);
                go.AddComponent<RectTransform>().anchoredPosition = new Vector2(0f, -0.52f);
                lanListContent = go.transform;
            }
            foreach (Transform child in lanListContent) Destroy(child.gameObject);
            if (rooms.Count == 0)
            {
                ShowLanInfo("Nenhuma sala encontrada. Confira se os 2 estão no mesmo Wi-Fi.");
                return;
            }
            ShowLanInfo($"Salas encontradas: {rooms.Count} — toque para entrar.");
            for (int i = 0; i < rooms.Count; i++)
            {
                string room = rooms[i];
                Button(lanListContent, room, new Vector2(0f, -i * 0.16f),
                    () => OnJoinLanRoomRequested?.Invoke(room));
            }
        }
    }
}
