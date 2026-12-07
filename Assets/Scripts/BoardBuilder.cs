// BoardBuilder.cs — constrói o tabuleiro 3D em tempo de execução.
// Tabuleiro flutuante a ~1,2 m na frente do jogador, células clicáveis com
// XRSimpleInteractable (raio do controle), X/O como malhas 3D geradas em
// código (X = duas barras cruzadas; O = toro procedural).
// Não há prefabs neste projeto de propósito: tudo é gerado aqui, para o
// projeto abrir limpo mesmo sem assets importados.
using System;
using System.Collections.Generic;
using UnityEngine;
using UnityEngine.XR.Interaction.Toolkit;
using UnityEngine.XR.Interaction.Toolkit.Interactables;

namespace RTZD.JogoDaVelha
{
    public class BoardBuilder : MonoBehaviour
    {
        public event Action<int> OnCellChosen;

        const float CellSize = 0.34f;   // lado de cada célula (m)
        const float Gap = 0.03f;        // espaçamento entre células
        readonly GameObject[] cellMarks = new GameObject[9];
        readonly Material[] winMaterials = new Material[9];
        GameObject boardRoot;
        Material cellMaterial, xMaterial, oMaterial, lineMaterial, winMaterial;

        void Awake()
        {
            cellMaterial = new Material(Shader.Find("Universal Render Pipeline/Lit"))
                { color = new Color(0.12f, 0.16f, 0.24f) };
            xMaterial = new Material(Shader.Find("Universal Render Pipeline/Lit"))
                { color = new Color(0.20f, 0.75f, 0.95f) };
            oMaterial = new Material(Shader.Find("Universal Render Pipeline/Lit"))
                { color = new Color(1.0f, 0.62f, 0.15f) };
            lineMaterial = new Material(Shader.Find("Universal Render Pipeline/Lit"))
                { color = new Color(0.85f, 0.88f, 0.95f) };
            winMaterial = new Material(Shader.Find("Universal Render Pipeline/Lit"))
                { color = new Color(0.35f, 1.0f, 0.45f) };
            BuildBoard();
        }

        void BuildBoard()
        {
            boardRoot = new GameObject("BoardRoot");
            boardRoot.transform.SetParent(transform, false);
            boardRoot.transform.localPosition = new Vector3(0f, 1.25f, 1.15f);
            boardRoot.transform.localRotation = Quaternion.Euler(8f, 0f, 0f);

            // Base do tabuleiro.
            var baseObj = GameObject.CreatePrimitive(PrimitiveType.Cube);
            baseObj.name = "BoardBase";
            baseObj.transform.SetParent(boardRoot.transform, false);
            float span = CellSize * 3 + Gap * 2;
            baseObj.transform.localScale = new Vector3(span + 0.12f, span + 0.12f, 0.06f);
            baseObj.GetComponent<Renderer>().material = cellMaterial;

            // Linhas da grade (4 barras).
            for (int i = 0; i < 2; i++)
            {
                float offset = -CellSize / 2f - Gap / 2f + i * (CellSize + Gap);
                CreateBar(new Vector3(offset, 0f, 0.045f), new Vector3(0.025f, span, 0.01f));
                CreateBar(new Vector3(0f, offset, 0.045f), new Vector3(span, 0.025f, 0.01f));
            }

            // 9 células clicáveis.
            for (int i = 0; i < 9; i++)
            {
                int row = i / 3, col = i % 3;
                float x = (col - 1) * (CellSize + Gap);
                float y = (1 - row) * (CellSize + Gap);
                var cell = GameObject.CreatePrimitive(PrimitiveType.Cube);
                cell.name = $"Cell_{i}";
                cell.transform.SetParent(boardRoot.transform, false);
                cell.transform.localPosition = new Vector3(x, y, 0.05f);
                cell.transform.localScale = new Vector3(CellSize, CellSize, 0.02f);
                var rend = cell.GetComponent<Renderer>();
                rend.material = new Material(cellMaterial) { color = new Color(0.18f, 0.23f, 0.34f) };
                winMaterials[i] = rend.material;

                // Interação por raio (XRI 2.x). O clique vem do gatilho do controle.
                var interactable = cell.AddComponent<XRSimpleInteractable>();
                int captured = i;
                interactable.selectEntered.AddListener(_ => OnCellChosen?.Invoke(captured));
                interactable.hoverEntered.AddListener(_ => HighlightCell(i, true));
                interactable.hoverExited.AddListener(_ => HighlightCell(i, false));
            }
        }

        void CreateBar(Vector3 pos, Vector3 scale)
        {
            var bar = GameObject.CreatePrimitive(PrimitiveType.Cube);
            bar.name = "GridLine";
            bar.transform.SetParent(boardRoot.transform, false);
            bar.transform.localPosition = pos;
            bar.transform.localScale = scale;
            bar.GetComponent<Renderer>().material = lineMaterial;
        }

        void HighlightCell(int i, bool on)
        {
            // O destaque é só visual; não muda o estado do jogo.
            var cell = boardRoot.transform.Find($"Cell_{i}");
            if (cell != null)
                cell.GetComponent<Renderer>().material.color =
                    on ? new Color(0.30f, 0.38f, 0.55f) : new Color(0.18f, 0.23f, 0.34f);
        }

        /// <summary>Redesenha as marcas conforme o tabuleiro e destaca a linha vencedora.</summary>
        public void RenderBoard(int[] boardState, int winningLine)
        {
            for (int i = 0; i < 9; i++)
            {
                if (cellMarks[i] != null) Destroy(cellMarks[i]);
                if (boardState[i] == TicTacToeLogic.Empty) continue;
                var cell = boardRoot.transform.Find($"Cell_{i}");
                cellMarks[i] = boardState[i] == TicTacToeLogic.X
                    ? CreateX(cell.transform) : CreateO(cell.transform);
            }
            // Linha vencedora em verde.
            if (winningLine >= 0)
            {
                foreach (int i in TicTacToeLogic.WinLines[winningLine])
                {
                    var cell = boardRoot.transform.Find($"Cell_{i}");
                    if (cell != null)
                        cell.GetComponent<Renderer>().material.color = new Color(0.20f, 0.55f, 0.30f);
                }
            }
        }

        GameObject CreateX(Transform parent)
        {
            var x = new GameObject("Mark_X");
            x.transform.SetParent(parent, false);
            x.transform.localPosition = new Vector3(0f, 0f, 0.02f);
            for (int k = 0; k < 2; k++)
            {
                var bar = GameObject.CreatePrimitive(PrimitiveType.Cube);
                bar.transform.SetParent(x.transform, false);
                bar.transform.localPosition = Vector3.zero;
                bar.transform.localRotation = Quaternion.Euler(0f, 0f, k == 0 ? 45f : -45f);
                bar.transform.localScale = new Vector3(0.05f, 0.30f, 0.02f);
                bar.GetComponent<Renderer>().material = xMaterial;
            }
            return x;
        }

        GameObject CreateO(Transform parent)
        {
            var o = new GameObject("Mark_O");
            o.transform.SetParent(parent, false);
            o.transform.localPosition = new Vector3(0f, 0f, 0.02f);
            var meshObj = new GameObject("Torus");
            meshObj.transform.SetParent(o.transform, false);
            meshObj.AddComponent<MeshFilter>().mesh = CreateTorusMesh(0.13f, 0.03f, 10, 28);
            meshObj.AddComponent<MeshRenderer>().material = oMaterial;
            return o;
        }

        // Toro procedural (anel) — evita depender de asset de malha.
        static Mesh CreateTorusMesh(float radius, float tube, int radialSegs, int tubularSegs)
        {
            var verts = new List<Vector3>();
            var tris = new List<int>();
            for (int j = 0; j <= tubularSegs; j++)
            {
                float u = (float)j / tubularSegs * Mathf.PI * 2f;
                for (int i = 0; i <= radialSegs; i++)
                {
                    float v = (float)i / radialSegs * Mathf.PI * 2f;
                    verts.Add(new Vector3(
                        (radius + tube * Mathf.Cos(v)) * Mathf.Cos(u),
                        (radius + tube * Mathf.Cos(v)) * Mathf.Sin(u),
                        tube * Mathf.Sin(v)));
                }
            }
            for (int j = 0; j < tubularSegs; j++)
                for (int i = 0; i < radialSegs; i++)
                {
                    int a = j * (radialSegs + 1) + i;
                    int b = a + radialSegs + 1;
                    tris.AddRange(new[] { a, b, a + 1, b, b + 1, a + 1 });
                }
            var mesh = new Mesh { name = "Torus" };
            mesh.SetVertices(verts);
            mesh.SetTriangles(tris, 0);
            mesh.RecalculateNormals();
            return mesh;
        }
    }
}
