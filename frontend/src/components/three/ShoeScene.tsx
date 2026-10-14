import React, { Suspense, Component, ErrorInfo, ReactNode } from "react";
import { Canvas } from "@react-three/fiber";
import { ContactShadows } from "@react-three/drei";
import * as THREE from "three";
import { ShoeModel } from "./ShoeModel";

interface ErrorBoundaryProps {
  fallback: ReactNode;
  children: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
}

class WebGLErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  constructor(props: ErrorBoundaryProps) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.warn("ShoeScene 3D render error, falling back to 2D image:", error, errorInfo);
  }

  render() {
    if (this.state.hasError) {
      return this.props.fallback;
    }
    return this.props.children;
  }
}

interface ShoeSceneProps {
  mousePos?: { x: number; y: number };
  scrollProgress?: number;
  stage?: number;
  cinematicProgress?: number;
  isDark?: boolean;
  className?: string;
  scale?: number;
  autoRotate?: boolean;
}

export function ShoeScene({
  mousePos = { x: 0, y: 0 },
  scrollProgress = 0,
  stage,
  cinematicProgress,
  isDark = false,
  className = "w-full h-full",
  scale = 1.0,
  autoRotate = false,
}: ShoeSceneProps) {
  // Minimal loading / fallback state
  const fallback2D = (
    <img
      src="/images/hero-sneaker-cutout.webp"
      alt="Giày sneaker SOLEVA"
      width="732"
      height="628"
      className="h-full w-full object-contain"
      loading="lazy"
      decoding="async"
    />
  );

  return (
    <div className={`relative ${className}`}>
      <WebGLErrorBoundary fallback={fallback2D}>
        <Suspense fallback={fallback2D}>
          <Canvas
            dpr={[1, 1.25]}
            camera={{ position: [0, 0, 2.5], fov: 36 }}
            performance={{ min: 0.6 }}
            gl={{
              antialias: true,
              alpha: true,
              powerPreference: "high-performance",
              toneMapping: THREE.ACESFilmicToneMapping,
              toneMappingExposure: isDark ? 1.35 : 1.25,
            }}
            className="w-full h-full pointer-events-none"
          >
            {/* Dynamic Studio Lighting that adapts to Light / Dark background */}
            <ambientLight intensity={isDark ? 0.75 : 1.15} />
            <directionalLight position={[4, 6, 4]} intensity={2.2} />
            <directionalLight position={[-4, 3, -2]} intensity={isDark ? 0.9 : 1.2} color="#f8fafc" />
            
            {/* Luminous Rim Light for cinematic drama against dark stage */}
            <directionalLight position={[0, 4, -4]} intensity={isDark ? 2.6 : 0.8} color="#e0f2fe" />
            <directionalLight position={[0, -2, 2]} intensity={0.5} color="#ffffff" />

            <ShoeModel
              mousePos={mousePos}
              scrollProgress={scrollProgress}
              stage={stage}
              cinematicProgress={cinematicProgress}
              scale={scale}
              autoRotate={autoRotate}
            />

            <ContactShadows
              position={[0, -0.48, 0]}
              opacity={isDark ? 0.6 : 0.35}
              scale={4.0}
              blur={2.2}
              far={1.8}
              frames={1}
            />
          </Canvas>
        </Suspense>
      </WebGLErrorBoundary>
    </div>
  );
}
