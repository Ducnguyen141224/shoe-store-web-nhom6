import React, { useRef, useMemo } from "react";
import { useFrame } from "@react-three/fiber";
import { useGLTF, Center } from "@react-three/drei";
import * as THREE from "three";
import { useReducedMotion } from "@/hooks/useReducedMotion";

interface ShoeModelProps {
  mousePos?: { x: number; y: number }; // normalized -1 to 1
  scrollProgress?: number; // 0 to 1
  stage?: number; // legacy discrete stage mode
  cinematicProgress?: number; // continuous 0 to 1 across Hero + 4 Stages
  scale?: number;
  autoRotate?: boolean;
}

// 5 continuous keyframes across Hero and the 4 Storytelling Stages
const CINEMATIC_KEYFRAMES = [
  { p: 0.0, rotX: 0.08, rotY: -0.42, rotZ: 0.01, posX: 0.0, posY: 0.0, scale: 1.0 }, // Hero Centerpiece
  { p: 0.3, rotX: 0.1, rotY: -0.48, rotZ: 0.0, posX: 0.16, posY: 0.0, scale: 1.05 }, // Stage 01: Form
  { p: 0.52, rotX: 0.78, rotY: -0.22, rotZ: -0.1, posX: 0.14, posY: -0.04, scale: 1.12 }, // Stage 02: Upper
  { p: 0.75, rotX: -0.62, rotY: 0.65, rotZ: 0.18, posX: -0.14, posY: 0.02, scale: 1.15 }, // Stage 03: Cushion
  { p: 1.0, rotX: -1.1, rotY: 1.35, rotZ: 0.32, posX: 0.16, posY: 0.0, scale: 1.08 }, // Stage 04: Outsole
];

function interpolateKeyframes(progress: number) {
  const clamped = Math.max(0, Math.min(1, progress));
  for (let i = 0; i < CINEMATIC_KEYFRAMES.length - 1; i++) {
    const kf1 = CINEMATIC_KEYFRAMES[i];
    const kf2 = CINEMATIC_KEYFRAMES[i + 1];
    if (clamped >= kf1.p && clamped <= kf2.p) {
      const t = (clamped - kf1.p) / (kf2.p - kf1.p);
      // Smooth cubic ease for segment interpolation
      const easeT = t * t * (3 - 2 * t);
      return {
        rotX: THREE.MathUtils.lerp(kf1.rotX, kf2.rotX, easeT),
        rotY: THREE.MathUtils.lerp(kf1.rotY, kf2.rotY, easeT),
        rotZ: THREE.MathUtils.lerp(kf1.rotZ, kf2.rotZ, easeT),
        posX: THREE.MathUtils.lerp(kf1.posX, kf2.posX, easeT),
        posY: THREE.MathUtils.lerp(kf1.posY, kf2.posY, easeT),
        scaleMult: THREE.MathUtils.lerp(kf1.scale, kf2.scale, easeT),
      };
    }
  }
  const last = CINEMATIC_KEYFRAMES[CINEMATIC_KEYFRAMES.length - 1];
  return {
    rotX: last.rotX,
    rotY: last.rotY,
    rotZ: last.rotZ,
    posX: last.posX,
    posY: last.posY,
    scaleMult: last.scale,
  };
}

export function ShoeModel({
  mousePos = { x: 0, y: 0 },
  scrollProgress = 0,
  stage,
  cinematicProgress,
  scale = 1.0,
  autoRotate = false,
}: ShoeModelProps) {
  const groupRef = useRef<THREE.Group>(null);
  const reducedMotion = useReducedMotion();

  // Load the user's actual GLB model: /models/sneaker.glb
  const gltf = useGLTF("/models/sneaker.glb");

  const { sceneClone, normalizedScale } = useMemo(() => {
    if (!gltf || !gltf.scene) {
      return { sceneClone: null, normalizedScale: scale };
    }

    const cloned = gltf.scene.clone(true);

    // 1. Process all meshes: compute vertex normals if missing, enhance PBR materials
    cloned.traverse((child) => {
      if ((child as THREE.Mesh).isMesh) {
        const mesh = child as THREE.Mesh;
        mesh.castShadow = true;
        mesh.receiveShadow = true;

        if (mesh.geometry) {
          if (!mesh.geometry.attributes.normal) {
            mesh.geometry.computeVertexNormals();
          }
          mesh.geometry.computeBoundingBox();
        }

        if (mesh.material) {
          const mat = (mesh.material as THREE.MeshStandardMaterial).clone();
          mat.side = THREE.DoubleSide;

          if (mat.roughness === 1 || mat.roughness === undefined) {
            mat.roughness = 0.52;
          }
          if (mat.metalness === undefined || mat.metalness === 0) {
            mat.metalness = 0.08;
          }

          mat.envMapIntensity = 1.4;

          if (mat.map) {
            mat.map.colorSpace = THREE.SRGBColorSpace;
            mat.map.needsUpdate = true;
          }

          mat.needsUpdate = true;
          mesh.material = mat;
        }
      }
    });

    // 2. Compute bounding box and normalize scale to ~1.55 units (occupies ~45-55% viewport width)
    const box = new THREE.Box3().setFromObject(cloned);
    const size = new THREE.Vector3();
    box.getSize(size);
    const maxDim = Math.max(size.x, size.y, size.z);

    const targetDim = 1.55;
    const baseScaleMultiplier = maxDim > 0 ? targetDim / maxDim : 1;

    return {
      sceneClone: cloned,
      normalizedScale: scale * baseScaleMultiplier,
    };
  }, [gltf, scale]);

  // Frame loop with smooth lerping / damping
  useFrame((state, delta) => {
    if (!groupRef.current) return;

    if (reducedMotion) {
      groupRef.current.rotation.set(0.1, -0.45, 0);
      groupRef.current.position.set(0, 0, 0);
      groupRef.current.scale.setScalar(normalizedScale);
      return;
    }

    const t = state.clock.getElapsedTime();
    let targetRotX = 0.08;
    let targetRotY = -0.42;
    let targetRotZ = 0.01;
    let targetPosX = 0;
    let targetPosY = 0;
    let targetScale = normalizedScale;

    // Responsive adjustment: scale down on narrow viewports
    const responsiveFactor = Math.min(1, state.viewport.width / 4.4);
    const mobileScaleMod = Math.max(0.72, responsiveFactor);

    if (cinematicProgress !== undefined) {
      // Continuous Cinematic Experience: smooth interpolation across 5 keyframes
      const interp = interpolateKeyframes(cinematicProgress);
      targetRotX = interp.rotX;
      targetRotY = interp.rotY;
      targetRotZ = interp.rotZ;
      targetPosX = interp.posX;
      targetPosY = interp.posY;
      targetScale = normalizedScale * interp.scaleMult * mobileScaleMod;

      // In Hero phase (progress < 0.28), apply floating oscillation + pointer tilt
      if (cinematicProgress < 0.28) {
        const heroFactor = 1 - cinematicProgress / 0.28;
        targetPosY += Math.sin(t * 1.5) * 0.035 * heroFactor;

        // Pointer-based tilt with damping
        const mouseTiltX = mousePos.y * 0.16 * heroFactor;
        const mouseTiltY = mousePos.x * 0.22 * heroFactor;
        targetRotX -= mouseTiltX;
        targetRotY += mouseTiltY;
        targetRotZ -= mousePos.x * 0.05 * heroFactor;
      }
    } else if (stage !== undefined) {
      // Discrete fallback mode
      switch (stage) {
        case 1:
          targetRotX = 0.1;
          targetRotY = -0.48;
          targetPosX = 0.16;
          break;
        case 2:
          targetRotX = 0.78;
          targetRotY = -0.22;
          targetRotZ = -0.1;
          targetPosX = 0.14;
          targetScale = normalizedScale * 1.12;
          break;
        case 3:
          targetRotX = -0.62;
          targetRotY = 0.65;
          targetRotZ = 0.18;
          targetPosX = -0.14;
          targetScale = normalizedScale * 1.15;
          break;
        case 4:
          targetRotX = -1.1;
          targetRotY = 1.35;
          targetRotZ = 0.32;
          targetPosX = 0.16;
          targetScale = normalizedScale * 1.08;
          break;
        default:
          break;
      }
      targetScale *= mobileScaleMod;
    } else {
      // Standalone hero fallback
      const mouseTiltX = mousePos.y * 0.18;
      const mouseTiltY = mousePos.x * 0.25;
      targetRotX = 0.08 - mouseTiltX + scrollProgress * 0.3;
      targetRotY = -0.42 + mouseTiltY + (autoRotate ? t * 0.15 : 0) + scrollProgress * 0.8;
      targetRotZ = -mousePos.x * 0.06;
      targetPosX = scrollProgress * 0.4;
      targetPosY = Math.sin(t * 1.5) * 0.035 - scrollProgress * 0.2;
      targetScale = normalizedScale * (1 - scrollProgress * 0.1) * mobileScaleMod;
    }

    // Smooth damping with Three.js MathUtils.lerp
    const damping = Math.min(delta * 5.0, 1);
    groupRef.current.rotation.x = THREE.MathUtils.lerp(groupRef.current.rotation.x, targetRotX, damping);
    groupRef.current.rotation.y = THREE.MathUtils.lerp(groupRef.current.rotation.y, targetRotY, damping);
    groupRef.current.rotation.z = THREE.MathUtils.lerp(groupRef.current.rotation.z, targetRotZ, damping);

    groupRef.current.position.x = THREE.MathUtils.lerp(groupRef.current.position.x, targetPosX, damping);
    groupRef.current.position.y = THREE.MathUtils.lerp(groupRef.current.position.y, targetPosY, damping);

    groupRef.current.scale.setScalar(
      THREE.MathUtils.lerp(groupRef.current.scale.x, targetScale, damping)
    );
  });

  if (!sceneClone) return null;

  return (
    <group ref={groupRef}>
      <Center>
        <primitive object={sceneClone} />
      </Center>
    </group>
  );
}

// Preload the user's actual sneaker model
useGLTF.preload("/models/sneaker.glb");
