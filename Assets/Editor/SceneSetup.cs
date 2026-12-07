// SceneSetup.cs — menu do editor: Jogo da Velha → Configurar Cena VR.
// Cria na cena aberta os objetos de XR/rede já configurados (XR Origin com
// os dois controles, NetworkManager + Unity Transport, GameBootstrap).
// Uso opcional: a cena já funciona sem ele, porque o GameBootstrap cria tudo
// em runtime. Serve para quem prefere ver/editar os objetos na cena.
#if UNITY_EDITOR
using Unity.Netcode;
using Unity.Netcode.Transports.UTP;
using UnityEngine;
using UnityEditor;
using UnityEngine.XR.Interaction.Toolkit;

namespace RTZD.JogoDaVelha
{
    public static class SceneSetup
    {
        [MenuItem("Jogo da Velha/Configurar Cena VR")]
        public static void ConfigureScene()
        {
            var bootstrap = Object.FindObjectOfType<GameBootstrap>();
            if (bootstrap == null)
            {
                var go = new GameObject("GameBootstrap");
                go.AddComponent<GameBootstrap>();
                Undo.RegisterCreatedObjectUndo(go, "Criar GameBootstrap");
            }

            if (Object.FindObjectOfType<XROrigin>() == null)
            {
                var origin = new GameObject("XR Origin");
                origin.AddComponent<XROrigin>();
                Undo.RegisterCreatedObjectUndo(origin, "Criar XR Origin");
            }

            var net = Object.FindObjectOfType<NetworkManager>();
            if (net == null)
            {
                var netGo = new GameObject("NetworkManager");
                net = netGo.AddComponent<NetworkManager>();
                netGo.AddComponent<UnityTransport>();
                Undo.RegisterCreatedObjectUndo(netGo, "Criar NetworkManager");
            }

            EditorUtility.DisplayDialog("Jogo da Velha VR",
                "Cena configurada: XR Origin, NetworkManager e GameBootstrap prontos.\n" +
                "Confira o XR Plug-in Management (OpenXR + Oculus Touch) e salve a cena.",
                "OK");
        }
    }
}
#endif
