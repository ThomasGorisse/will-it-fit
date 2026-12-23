"""Splits the legs of the iOS sofas from their body, so the app can draw a sofa carried without them.

    python3 -m venv /tmp/usd && /tmp/usd/bin/pip install usd-core numpy
    /tmp/usd/bin/python tools/furniture/split_sofa_legs.py ios/WillItFitApp/Models

Each sofa is one textured mesh made of loose parts. The legs are the parts that touch the floor;
they move to a second mesh named "legs", next to the first and with its material. Nothing else changes.
"""
import pathlib, sys, tempfile, zipfile
import numpy as np
from pxr import Sdf, Usd, UsdGeom, UsdUtils

FLOOR = 0.02  # a part that starts lower than this share of the height stands on the floor


def parts(faces, points):
    """One label per triangle: the loose part it belongs to, points at the same place being one."""
    _, same = np.unique(np.round(points, 5), axis=0, return_inverse=True)
    same = same.ravel()
    parent = list(range(same.max() + 1))

    def root(a):
        while parent[a] != a:
            parent[a] = parent[parent[a]]
            a = parent[a]
        return a

    for a, b, c in same[faces]:
        parent[root(a)] = root(b)
        parent[root(b)] = root(c)
    return np.array([root(a) for a in same[faces][:, 0]])


def keep(mesh, chosen, faces):
    """Leaves only the [chosen] triangles in [mesh], with their own points, normals and coordinates."""
    corners = np.repeat(chosen, 3)
    used, index = np.unique(faces[chosen].ravel(), return_inverse=True)
    points = np.array(mesh.GetPointsAttr().Get())
    mesh.GetFaceVertexIndicesAttr().Set(index.ravel().astype(int).tolist())
    mesh.GetFaceVertexCountsAttr().Set([3] * int(chosen.sum()))
    kept = points[used]
    mesh.GetPointsAttr().Set([tuple(map(float, p)) for p in kept])
    mesh.GetExtentAttr().Set([tuple(map(float, kept.min(0))), tuple(map(float, kept.max(0)))])
    if mesh.GetNormalsAttr().HasAuthoredValue():
        assert mesh.GetNormalsInterpolation() == "faceVarying"
        normals = np.array(mesh.GetNormalsAttr().Get())
        mesh.GetNormalsAttr().Set([tuple(map(float, n)) for n in normals[corners]])
    for primvar in UsdGeom.PrimvarsAPI(mesh).GetPrimvars():
        if primvar.GetInterpolation() != "faceVarying":
            continue
        values = primvar.ComputeFlattened()
        if primvar.IsIndexed():
            primvar.BlockIndices()
        primvar.Set([tuple(map(float, v)) for v in np.array(values)[corners]])


def split(path):
    with tempfile.TemporaryDirectory() as folder:
        with zipfile.ZipFile(path) as package:
            names = package.namelist()
            package.extractall(folder)
        root = pathlib.Path(folder, names[0])  # the first file of a USDZ is its stage
        stage = Usd.Stage.Open(str(root))
        meshes = [p for p in stage.Traverse() if p.IsA(UsdGeom.Mesh)]
        if any(p.GetName() == "legs" for p in meshes):
            return print(f"{path.name}: already split")
        body = meshes[0]
        assert len(meshes) == 1, f"{path.name}: {len(meshes)} meshes"
        legs = body.GetPath().GetParentPath().AppendChild("legs")
        layer = stage.GetRootLayer()
        assert Sdf.CopySpec(layer, body.GetPath(), layer, legs)
        mesh = UsdGeom.Mesh(body)
        faces = np.array(mesh.GetFaceVertexIndicesAttr().Get()).reshape(-1, 3)
        local = np.array(mesh.GetPointsAttr().Get())
        matrix = np.array(UsdGeom.Xformable(body).ComputeLocalToWorldTransform(0))
        height = (np.c_[local, np.ones(len(local))] @ matrix)[:, 1]
        low, high = height.min(), height.max()
        label = parts(faces, local)
        standing = np.zeros(len(faces), bool)
        for part in np.unique(label):
            chosen = label == part
            if (height[faces[chosen]].min() - low) / (high - low) < FLOOR:
                standing |= chosen
        assert 0 < standing.sum() < len(faces) / 5, f"{path.name}: {standing.sum()} triangles of legs"
        under = (height[faces[~standing]].min() - low) / (high - low)
        keep(mesh, ~standing, faces)
        keep(UsdGeom.Mesh(stage.GetPrimAtPath(legs)), standing, faces)
        # A new file rather than a save in place, which keeps the old arrays in the binary.
        small = root.with_name("small.usdc")
        layer.Export(str(small))
        del stage, layer, mesh, body
        small.replace(root)
        made = pathlib.Path(folder, "made.usdz")
        assert UsdUtils.CreateNewUsdzPackage(Sdf.AssetPath(str(root)), str(made))
        path.write_bytes(made.read_bytes())
        print(f"{path.name}: {standing.sum()} triangles of legs, body from {under:.3f} of the height")


for name in ("sofa2", "sofa2_miss", "sofa3", "sofa3_miss"):
    split(pathlib.Path(sys.argv[1], f"{name}.usdz"))
