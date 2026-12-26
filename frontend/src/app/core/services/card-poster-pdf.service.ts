import { Injectable, inject } from '@angular/core';
import { CountryFlagService } from './country-flag.service';
import { FighterPhotoService } from './fighter-photo.service';

export interface PosterFighter {
  name: string;
  nationality?: string;
  photoUrl?: string;
  champion?: boolean;
  mediaRank?: number | null;
  metaRank?: number | null;
}

export interface PosterFight {
  boutType: string;
  division?: string;
  titleFight?: boolean;
  interimTitle?: boolean;
  fighterA: PosterFighter;
  fighterB: PosterFighter;
}

export interface PosterCardData {
  name: string;
  type?: string;
  eventDate?: string;
  city?: string;
  country?: string;
  arenaName?: string;
  mainCardTime?: string;
  prelimTime?: string;
  fights: PosterFight[];
}

interface PosterTheme {
  id: string;
  label: string;
  labelEn: string;
  dark: boolean;
  accent: string;
  secondary: string;
  bgBase: string;
  bgGradient: string;
  textMain: string;
  textSub: string;
  divider: string;
  artStyle: 'rays' | 'lasers' | 'speedlines' | 'cracks' | 'topo' | 'circuit' | 'aurora' | 'flames' | 'liquid' | 'prism' | 'nebula' | 'lightning' | 'marble' | 'swirl' | 'glitch' | 'kaleido' | 'themed' | 'octagon-pattern' | 'graffiti' | 'dunes' | 'waves' | 'neon-grid' | 'shards' | 'brush' | 'skyline' | 'ufc-official' | 'ufc-331-pop' | 'ufc-316-ember' | 'fn-skyline-gold' | 'fn-arena-perspective' | 'octagon-gold' | 'brazil-kinetic';
}

const POSTER_THEMES: PosterTheme[] = [
  {
    id: 'ufc-official-paramount',
    label: 'UFC Fight Night · Paramount+',
    labelEn: 'Official UFC · Paramount+',
    dark: true,
    accent: '#ffffff',
    secondary: '#7fb2dd',
    bgBase: '#050505',
    bgGradient: 'radial-gradient(ellipse at 50% 0%, rgba(255,255,255,0.09) 0%, transparent 46%), linear-gradient(180deg, #111111 0%, #050505 42%, #000000 100%)',
    textMain: '#ffffff',
    textSub: '#d9d9d9',
    divider: 'rgba(255,255,255,0.20)',
    artStyle: 'ufc-official',
  },
  {
    id: 'ufc-numbered-gold',
    label: 'UFC Numerado · Dourado',
    labelEn: 'Numbered UFC · Gold',
    dark: true,
    accent: '#ffffff',
    secondary: '#f5d67b',
    bgBase: '#050505',
    bgGradient: 'radial-gradient(ellipse at 50% 0%, rgba(255,255,255,0.09) 0%, transparent 46%), linear-gradient(180deg, #111111 0%, #050505 42%, #000000 100%)',
    textMain: '#ffffff',
    textSub: '#d9d9d9',
    divider: 'rgba(212,175,55,0.30)',
    artStyle: 'ufc-official',
  },
  {
    id: 'vegas-gold', label: 'Las Vegas Dourado', labelEn: 'Vegas Gold', dark: true,
    accent: '#d4af37', secondary: '#f5d67b', bgBase: '#0d0a04',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(212,175,55,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(138,109,31,0.34) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #241a08 0%, #0d0a04 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'skyline',
  },
  {
    id: 'abu-dhabi', label: 'Abu Dhabi Deserto', labelEn: 'Abu Dhabi Desert', dark: true,
    accent: '#e0a458', secondary: '#f3d2a0', bgBase: '#140b04',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(224,164,88,0.44) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(122,74,33,0.40) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #2b1808 0%, #140b04 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'dunes',
  },
  {
    id: 'rio-brazil', label: 'Rio Brasil', labelEn: 'Rio Brazil', dark: true,
    accent: '#22c55e', secondary: '#eab308', bgBase: '#04140a',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(234,179,8,0.36) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(22,163,74,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #07240f 0%, #04140a 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'brush',
  },
  {
    id: 'miami-neon', label: 'Miami Neon', labelEn: 'Miami Neon', dark: true,
    accent: '#ec4899', secondary: '#06b6d4', bgBase: '#12041f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(236,72,153,0.44) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(6,182,212,0.38) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #1d0733 0%, #12041f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'neon-grid',
  },
  {
    id: 'london-royal', label: 'Londres Royal', labelEn: 'London Royal', dark: true,
    accent: '#3b82f6', secondary: '#dc2626', bgBase: '#050b1c',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(59,130,246,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(220,38,38,0.34) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0a1738 0%, #050b1c 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'octagon-pattern',
  },
  {
    id: 'tokyo-neon', label: 'Tóquio Neon', labelEn: 'Tokyo Neon', dark: true,
    accent: '#f43f5e', secondary: '#fda4af', bgBase: '#160409',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(244,63,94,0.46) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(255,255,255,0.16) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #2b0714 0%, #160409 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'graffiti',
  },
  {
    id: 'mexico', label: 'Cidade do México', labelEn: 'Mexico City', dark: true,
    accent: '#16a34a', secondary: '#dc2626', bgBase: '#04120a',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(220,38,38,0.36) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(22,163,74,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #08240f 0%, #04120a 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'brush',
  },
  {
    id: 'ireland', label: 'Dublin Verde', labelEn: 'Dublin Green', dark: true,
    accent: '#22c55e', secondary: '#f97316', bgBase: '#04140a',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(249,115,22,0.34) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(34,197,94,0.44) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #072a12 0%, #04140a 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'waves',
  },
  {
    id: 'paris', label: 'Paris Violeta', labelEn: 'Paris Violet', dark: true,
    accent: '#818cf8', secondary: '#eab308', bgBase: '#0b0820',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(99,102,241,0.44) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(234,179,8,0.30) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #171038 0%, #0b0820 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'shards',
  },
  {
    id: 'sydney', label: 'Sydney Oceano', labelEn: 'Sydney Ocean', dark: true,
    accent: '#0ea5e9', secondary: '#f59e0b', bgBase: '#03121f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(245,158,11,0.34) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(14,165,233,0.44) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #06263d 0%, #03121f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'waves',
  },
  {
    id: 'ice', label: 'Gelo Ártico', labelEn: 'Arctic Ice', dark: true,
    accent: '#7dd3fc', secondary: '#e0f2fe', bgBase: '#04101c',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(125,211,252,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(224,242,254,0.20) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0a2438 0%, #04101c 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'shards',
  },
  {
    id: 'inferno', label: 'Inferno Vermelho', labelEn: 'Red Inferno', dark: true,
    accent: '#ef4444', secondary: '#f97316', bgBase: '#160404',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(249,115,22,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(239,68,68,0.46) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #2b0808 0%, #160404 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'brush',
  },
  {
    id: 'cosmic', label: 'Cósmico Roxo', labelEn: 'Cosmic Purple', dark: true,
    accent: '#a855f7', secondary: '#ec4899', bgBase: '#0e041f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(236,72,153,0.38) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(168,85,247,0.46) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #1d0838 0%, #0e041f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'neon-grid',
  },
  {
    id: 'fight-night-blue', label: 'Fight Night Azul', labelEn: 'Fight Night Blue', dark: true,
    accent: '#38bdf8', secondary: '#2563eb', bgBase: '#04101f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(56,189,248,0.40) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(37,99,235,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0a2440 0%, #04101f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'octagon-pattern',
  },
  {
    id: 'octagon-blue', label: 'Octógono Azul', labelEn: 'Blue Octagon', dark: true,
    accent: '#38bdf8', secondary: '#2563eb', bgBase: '#06182e',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(56,189,248,0.45) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(37,99,235,0.45) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0b2c52 0%, #06182e 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'octagon-pattern',
  },
  {
    id: 'graffiti-pink', label: 'Grafite Rosa', labelEn: 'Pink Graffiti', dark: true,
    accent: '#ec4899', secondary: '#f472b6', bgBase: '#2b0418',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(236,72,153,0.55) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(190,24,93,0.50) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #4a0a2c 0%, #2b0418 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'graffiti',
  },
  {
    id: 'liquid-chrome', label: 'Cromo Líquido', labelEn: 'Liquid Chrome', dark: true,
    accent: '#c0c8d8', secondary: '#7c8db5', bgBase: '#07090f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(192,200,216,0.40) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(124,141,181,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #101623 0%, #07090f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'liquid',
  },
  {
    id: 'prism', label: 'Prisma Holográfico', labelEn: 'Holographic Prism', dark: true,
    accent: '#f472b6', secondary: '#22d3ee', bgBase: '#0d0518',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(244,114,182,0.48) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(34,211,238,0.44) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #1c0a33 0%, #0d0518 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'prism',
  },
  {
    id: 'nebula', label: 'Nebulosa Cósmica', labelEn: 'Cosmic Nebula', dark: true,
    accent: '#a855f7', secondary: '#38bdf8', bgBase: '#05030f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(168,85,247,0.50) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(56,189,248,0.40) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #120733 0%, #05030f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'nebula',
  },
  {
    id: 'lightning', label: 'Tempestade Elétrica', labelEn: 'Electric Storm', dark: true,
    accent: '#facc15', secondary: '#38bdf8', bgBase: '#04070f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(250,204,21,0.36) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(56,189,248,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0a1226 0%, #04070f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'lightning',
  },
  {
    id: 'marble-gold', label: 'Mármore Dourado', labelEn: 'Gold Marble', dark: true,
    accent: '#d4af37', secondary: '#f5e7c1', bgBase: '#0a0906',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(212,175,55,0.36) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(245,231,193,0.22) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #171307 0%, #0a0906 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'marble',
  },
  {
    id: 'swirl', label: 'Espiral Psicodélica', labelEn: 'Psychedelic Swirl', dark: true,
    accent: '#ec4899', secondary: '#a3e635', bgBase: '#12041a',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(236,72,153,0.48) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(163,230,53,0.36) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #220736 0%, #12041a 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'swirl',
  },
  {
    id: 'glitch', label: 'Glitch Neon', labelEn: 'Neon Glitch', dark: true,
    accent: '#22d3ee', secondary: '#f43f5e', bgBase: '#050508',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(34,211,238,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(244,63,94,0.44) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0d0d18 0%, #050508 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'glitch',
  },
  {
    id: 'kaleido', label: 'Caleidoscópio', labelEn: 'Kaleidoscope', dark: true,
    accent: '#f59e0b', secondary: '#8b5cf6', bgBase: '#0d0514',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(245,158,11,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(139,92,246,0.46) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #1c0a2e 0%, #0d0514 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'kaleido',
  },
  {
    id: 'sunburst', label: 'Raios de Sol', labelEn: 'Sunburst Rays', dark: true,
    accent: '#f59e0b', secondary: '#dc2626', bgBase: '#160a02',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(245,158,11,0.46) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(220,38,38,0.40) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #2e1503 0%, #160a02 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'rays',
  },
  {
    id: 'laser-show', label: 'Show de Lasers', labelEn: 'Laser Show', dark: true,
    accent: '#22d3ee', secondary: '#e879f9', bgBase: '#04040f',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(34,211,238,0.44) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(232,121,249,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0d0530 0%, #04040f 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'lasers',
  },
  {
    id: 'manga-speed', label: 'Linhas de Impacto', labelEn: 'Impact Lines', dark: true,
    accent: '#ffffff', secondary: '#f43f5e', bgBase: '#0a0a0c',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(255,255,255,0.26) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(244,63,94,0.42) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #1a0a10 0%, #0a0a0c 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'speedlines',
  },
  {
    id: 'shattered', label: 'Vidro Quebrado', labelEn: 'Shattered Glass', dark: true,
    accent: '#7dd3fc', secondary: '#e0f2fe', bgBase: '#04101c',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(125,211,252,0.40) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(224,242,254,0.22) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #0a2438 0%, #04101c 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'cracks',
  },
  {
    id: 'topo', label: 'Mapa Topográfico', labelEn: 'Topographic', dark: true,
    accent: '#34d399', secondary: '#0ea5e9', bgBase: '#03120c',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(52,211,153,0.38) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(14,165,233,0.38) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #06231a 0%, #03120c 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'topo',
  },
  {
    id: 'circuit', label: 'Circuito Cyber', labelEn: 'Cyber Circuit', dark: true,
    accent: '#22ffaa', secondary: '#0ea5e9', bgBase: '#02120c',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(34,255,170,0.36) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(14,165,233,0.40) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #04231a 0%, #02120c 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'circuit',
  },
  {
    id: 'aurora', label: 'Aurora Boreal', labelEn: 'Aurora', dark: true,
    accent: '#34d399', secondary: '#a855f7', bgBase: '#030b14',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(52,211,153,0.42) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(168,85,247,0.44) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #071a2e 0%, #030b14 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'aurora',
  },
  {
    id: 'flames', label: 'Chamas', labelEn: 'Flames', dark: true,
    accent: '#f97316', secondary: '#dc2626', bgBase: '#140402',
    bgGradient: 'radial-gradient(ellipse at 85% 6%, rgba(249,115,22,0.48) 0%, transparent 52%), radial-gradient(ellipse at 8% 34%, rgba(220,38,38,0.44) 0%, transparent 55%), radial-gradient(ellipse at 50% 118%, rgba(0,0,0,0.70) 0%, transparent 62%), linear-gradient(165deg, #2e0d03 0%, #140402 58%, #000000 100%)',
    textMain: '#ffffff', textSub: '#e5e7eb', divider: 'rgba(255,255,255,0.20)', artStyle: 'flames',
  },
  {
    id: 'fn-arena-perspective',
    label: 'Arena Perspectiva',
    labelEn: 'Arena Perspective',
    dark: true,
    accent: '#f43f5e',
    secondary: '#6366f1',
    bgBase: '#120d26',
    bgGradient: 'radial-gradient(ellipse at 50% 0%, rgba(244,114,182,0.42) 0%, rgba(99,102,241,0.22) 38%, transparent 68%), radial-gradient(circle at 18% 45%, rgba(220,38,38,0.28), transparent 45%), linear-gradient(180deg, #2a183b 0%, #1c1b42 42%, #0c1022 100%)',
    textMain: '#ffffff',
    textSub: '#e2e8f0',
    divider: 'rgba(255,255,255,0.22)',
    artStyle: 'fn-arena-perspective',
  },
  {
    id: 'fn-skyline-gold',
    label: 'Skyline Dourado',
    labelEn: 'Gold Skyline',
    dark: true,
    accent: '#f59e0b',
    secondary: '#fbbf24',
    bgBase: '#060608',
    bgGradient: 'radial-gradient(ellipse at 50% 34%, rgba(217,119,6,0.28) 0%, rgba(120,53,15,0.14) 38%, transparent 65%), linear-gradient(90deg, #040406 0%, #14100a 50%, #040406 100%)',
    textMain: '#ffffff',
    textSub: '#d1d5db',
    divider: 'rgba(245,158,11,0.26)',
    artStyle: 'fn-skyline-gold',
  },
  {
    id: 'ufc-331-pop',
    label: 'PPV Vibrante 331',
    labelEn: 'Vibrant PPV 331',
    dark: true,
    accent: '#facc15',
    secondary: '#ec4899',
    bgBase: '#2e1065',
    bgGradient: 'linear-gradient(180deg, #1e1b4b 0%, #5b21b6 26%, #9d174d 54%, #ea580c 80%, #eab308 100%)',
    textMain: '#ffffff',
    textSub: '#f8fafc',
    divider: 'rgba(255,255,255,0.28)',
    artStyle: 'ufc-331-pop',
  },
  {
    id: 'ufc-316-ember',
    label: 'Brasas 316',
    labelEn: 'Crimson Embers 316',
    dark: true,
    accent: '#eab308',
    secondary: '#dc2626',
    bgBase: '#070506',
    bgGradient: 'radial-gradient(circle at 0% 25%, rgba(220,38,38,0.42), transparent 36%), radial-gradient(circle at 100% 30%, rgba(220,38,38,0.42), transparent 36%), radial-gradient(circle at 5% 80%, rgba(185,28,28,0.36), transparent 38%), radial-gradient(circle at 95% 82%, rgba(185,28,28,0.36), transparent 38%), linear-gradient(180deg, #0b0607 0%, #060608 55%, #0d0506 100%)',
    textMain: '#ffffff',
    textSub: '#cbd5e1',
    divider: 'rgba(220,38,38,0.30)',
    artStyle: 'ufc-316-ember',
  },
  {
    id: 'octagon-gold',
    label: 'Ouro Las Vegas',
    labelEn: 'Vegas Gold PPV',
    dark: true,
    accent: '#eab308',
    secondary: '#f59e0b',
    bgBase: '#090a0f',
    bgGradient: 'radial-gradient(circle at 50% 12%, rgba(234,179,8,0.26), transparent 54%), linear-gradient(180deg, #0b0c12 0%, #11131c 52%, #07080c 100%)',
    textMain: '#f9fafb',
    textSub: '#cbd5e1',
    divider: 'rgba(234,179,8,0.28)',
    artStyle: 'octagon-gold',
  },
  {
    id: 'brazil-kinetic',
    label: 'Arena Brasil',
    labelEn: 'Brazil Kinetic',
    dark: false,
    accent: '#16a34a',
    secondary: '#eab308',
    bgBase: '#f8fafc',
    bgGradient: 'radial-gradient(circle at 12% 18%, rgba(22,163,74,0.18), transparent 45%), radial-gradient(circle at 88% 82%, rgba(234,179,8,0.20), transparent 45%), linear-gradient(180deg, #ffffff 0%, #f1f8f4 100%)',
    textMain: '#0b0d12',
    textSub: '#334155',
    divider: 'rgba(22,163,74,0.22)',
    artStyle: 'brazil-kinetic',
  },
];

@Injectable({ providedIn: 'root' })
export class CardPosterPdfService {
  private readonly flags = inject(CountryFlagService);
  private readonly photos = inject(FighterPhotoService);
  private lastThemeIndex = -1;

  openPosterPdf(card: PosterCardData, lang: 'pt' | 'en' = 'pt'): void {
    this.photos.resolveMissing((card.fights || []).flatMap((f) => [f.fighterA, f.fighterB]));
    // Official UFC / Paramount+ key-art look is the default; other themes stay in the toolbar.
    const nextIdx = card.type === 'FIGHT_NIGHT' ? 0 : 1;
    this.lastThemeIndex = nextIdx;

    const html = this.buildPosterHtml(card, POSTER_THEMES[nextIdx], lang);
    const win = window.open('', '_blank', 'width=1020,height=1300');
    if (!win) {
      alert('Permita pop-ups para visualizar e baixar o PDF do card.');
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
  }

  private buildPosterHtml(card: PosterCardData, initialTheme: PosterTheme, lang: 'pt' | 'en'): string {
    const sorted = [...(card.fights || [])].sort((a, b) => this.boutRank(a.boutType) - this.boutRank(b.boutType));
    const mainAll = sorted.filter((f) => ['MAIN_EVENT', 'CO_MAIN_EVENT', 'MAIN_CARD'].includes(f.boutType));
    const prelims = sorted.filter((f) => f.boutType === 'PRELIMS');
    const early = sorted.filter((f) => f.boutType === 'EARLY_PRELIMS');

    const featured = mainAll.slice(0, 2);
    const mainRest = mainAll.slice(2);

    const dateBadge = this.formatPosterDate(card.eventDate, lang);
    const locationLine = [card.arenaName, card.city, card.country].filter(Boolean).join(' · ');
    const eventTag = card.type === 'FIGHT_NIGHT' ? 'UFC FIGHT NIGHT' : 'UFC · AO VIVO NO PARAMOUNT+';
    const isFightNight = card.type === 'FIGHT_NIGHT';
    const lblMain = isFightNight ? 'CARD PRINCIPAL' : 'MAIN CARD';
    const lblMainTime = card.mainCardTime || (isFightNight ? '15H' : '9P ET');
    const lblPrelims = isFightNight
      ? 'CARD PRELIMINAR ' + (card.prelimTime || '12H')
      : 'PRELIMS ' + (card.prelimTime || '7P ET');
    const lblEarly = isFightNight ? 'PRELIMINARES INICIAIS' : 'EARLY PRELIMS 5P ET';
    const lblPrint = lang === 'en' ? 'Save / Print PDF' : 'Salvar / Imprimir PDF';
    const lblClose = lang === 'en' ? 'Close' : 'Fechar';
    const lblPick = lang === 'en' ? 'Designer Theme:' : 'Fundo Temático:';
    const lblRandom = lang === 'en' ? 'New Random Art' : 'Novo Fundo';
    const lblUpload = lang === 'en' ? 'Upload Background' : 'Enviar Fundo';
    const themesJson = JSON.stringify(POSTER_THEMES);
    const allArtworks = Object.fromEntries(
      POSTER_THEMES.map((t) => [t.id, this.renderDesignerArtwork(t, card.name)]),
    );
    const artworksJson = JSON.stringify(allArtworks);

    return `<!doctype html>
<html lang="${lang === 'en' ? 'en' : 'pt-BR'}">
<head>
<meta charset="utf-8" />
<title>${this.esc(card.name)} — Poster Oficial</title>
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Great+Vibes&family=Oswald:wght@500;600;700&family=Barlow+Condensed:ital,wght@0,600;0,700;0,800;0,900;1,700;1,800;1,900&family=Inter:wght@500;600;700&display=swap" rel="stylesheet" />
<style>
  @page { size: A4 portrait; margin: 5mm; }
  * { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
  :root {
    --theme-accent: ${initialTheme.accent};
    --theme-secondary: ${initialTheme.secondary};
    --poster-bg: ${initialTheme.bgGradient};
    --poster-base: ${initialTheme.bgBase};
    --text-main: ${initialTheme.textMain};
    --text-sub: ${initialTheme.textSub};
    --divider: ${initialTheme.divider};
  }
  body {
    margin: 0;
    background: #14161c;
    color: var(--text-main);
    font-family: 'Barlow Condensed', 'Arial Narrow', Impact, sans-serif;
  }

  .toolbar {
    position: sticky;
    top: 0;
    z-index: 50;
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    padding: 10px 18px;
    background: #0d0e12;
    border-bottom: 1px solid rgba(255,255,255,.12);
    color: #f3f4f6;
    font-family: 'Inter', sans-serif;
    font-size: 12px;
  }
  .theme-picker { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
  .theme-dot {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: #1d2028;
    color: #e5e7eb;
    border: 1px solid rgba(255,255,255,.15);
    border-radius: 999px;
    padding: 4px 10px;
    cursor: pointer;
    font-size: 11px;
    font-weight: 600;
  }
  .theme-dot.active { border-color: #fff; background: #2b303d; }
  .btn-random {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: linear-gradient(135deg, #2563eb, #1d4ed8);
    color: #fff;
    border: 0;
    border-radius: 999px;
    padding: 5px 11px;
    cursor: pointer;
    font-size: 11px;
    font-weight: 700;
  }
  .swatch { width: 10px; height: 10px; border-radius: 50%; display: inline-block; }
  .btn-upload {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: #14532d;
    color: #dcfce7;
    border: 1px solid rgba(74,222,128,0.4);
    border-radius: 999px;
    padding: 4px 11px;
    cursor: pointer;
    font-size: 11px;
    font-weight: 700;
  }
  .user-bg-list { display: inline-flex; align-items: center; gap: 5px; flex-wrap: wrap; }
  .user-bg-chip {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: #1d2028;
    color: #f3f4f6;
    border: 1px solid rgba(255,255,255,0.2);
    border-radius: 999px;
    padding: 3px 8px;
    font-size: 11px;
    font-weight: 600;
    cursor: pointer;
  }
  .user-bg-chip.active { border-color: #4ade80; background: #14532d; }
  .user-bg-thumb { width: 14px; height: 14px; border-radius: 3px; object-fit: cover; }
  .user-bg-del { background: transparent; border: 0; color: #fca5a5; cursor: pointer; font-weight: 800; padding: 0 2px; font-size: 12px; line-height: 1; }
  .custom-color { display: inline-flex; align-items: center; gap: 5px; background: #1d2028; padding: 3px 8px; border-radius: 999px; border: 1px solid rgba(255,255,255,.15); }
  .custom-color input { width: 22px; height: 18px; border: 0; padding: 0; background: transparent; cursor: pointer; }
  .toolbar-actions { display: flex; gap: 8px; }
  .btn-print { background: linear-gradient(135deg, #e10600, #b80500); color: #fff; border: 0; padding: 8px 16px; border-radius: 7px; font-weight: 700; cursor: pointer; font-size: 12.5px; }
  .btn-close { background: #23262f; color: #e5e7eb; border: 1px solid rgba(255,255,255,.15); padding: 8px 12px; border-radius: 7px; cursor: pointer; font-size: 12.5px; }

  .sheet-wrap { padding: 16px 12px 26px; display: flex; justify-content: center; }

  .poster {
    position: relative;
    width: 100%;
    max-width: 800px;
    background-color: var(--poster-base);
    background-image: var(--poster-bg);
    color: var(--text-main);
    box-shadow: 0 24px 60px rgba(0, 0, 0, 0.55);
    border: 1px solid rgba(255,255,255,0.14);
    overflow: hidden;
  }
  .poster-custom-bg {
    position: absolute;
    inset: 0;
    background-size: cover;
    background-position: center;
    background-repeat: no-repeat;
    z-index: 0;
    display: none;
  }
  .poster-custom-bg::after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(180deg, rgba(0,0,0,0.22) 0%, rgba(0,0,0,0.34) 100%);
  }
  .poster-art {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
    z-index: 0;
  }
  .poster-art svg {
    width: 100%;
    height: 100%;
    display: block;
  }
  .poster-inner { position: relative; z-index: 1; display: flex; flex-direction: column; }

  .hero-3col {
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: start;
    gap: 10px;
    padding: 14px 18px 8px;
  }
  .hero-center {
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    min-width: 190px;
  }
  .center-shield {
    background: #050507;
    color: #fff;
    padding: 14px 22px 12px;
    text-align: center;
    width: 100%;
    border: 1px solid rgba(255,255,255,0.18);
    border-bottom: 3px solid var(--theme-accent);
    box-shadow: 0 10px 24px rgba(0,0,0,0.45);
  }
  .event-title {
    font-size: 30px;
    font-weight: 900;
    font-style: italic;
    letter-spacing: .03em;
    text-transform: uppercase;
    line-height: .94;
    color: var(--theme-accent);
  }
  .event-type-sub {
    margin-top: 3px;
    font-size: 10px;
    font-weight: 700;
    letter-spacing: .16em;
    text-transform: uppercase;
    color: #cbd5e1;
  }
  .hero-main-label {
    margin-top: 12px;
    font-size: 20px;
    font-weight: 900;
    letter-spacing: .06em;
    text-transform: uppercase;
    color: var(--text-main);
    text-shadow: 0 2px 10px rgba(0,0,0,0.55);
  }
  .hero-sub-meta {
    margin-top: 2px;
    font-family: 'Inter', sans-serif;
    font-size: 9.5px;
    font-weight: 700;
    letter-spacing: .08em;
    text-transform: uppercase;
    color: var(--text-sub);
  }

  .hero-3col .bout-card { padding: 0; }
  .hero-3col .fighter-slot { width: 102px; height: 128px; }
  .hero-3col .bout-names { font-size: 20px; margin-top: 5px; }
  .hero-3col .bout-div { font-size: 9.5px; }

  .featured-single {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 12px 18px 8px;
    gap: 10px;
  }
  .featured-single .fighter-slot { width: 112px; height: 138px; }
  .featured-single .bout-names { font-size: 23px; }

  /* Single-row adaptive grids matching official UFC 4-col / N-col rows */
  .adaptive-row {
    display: grid;
    gap: 10px;
    padding: 8px 16px 10px;
    align-items: start;
  }
  .adaptive-row .bout-card { min-width: 0; }
  .adaptive-row .photos { gap: 3px; }
  .adaptive-row.cols-1 .fighter-slot,
  .adaptive-row.cols-2 .fighter-slot,
  .adaptive-row.cols-3 .fighter-slot { width: 82px; height: 102px; }
  .adaptive-row.cols-4 .fighter-slot { width: 72px; height: 90px; }
  .adaptive-row.cols-5 .fighter-slot { width: 58px; height: 74px; }
  .adaptive-row.cols-6 .fighter-slot { width: 48px; height: 62px; }

  .adaptive-row.cols-4 .bout-names { font-size: 13.5px; }
  .adaptive-row.cols-5 .bout-names { font-size: 11.5px; }
  .adaptive-row.cols-6 .bout-names { font-size: 10px; }
  .adaptive-row.cols-5 .bout-div,
  .adaptive-row.cols-6 .bout-div { font-size: 7.5px; }
  .adaptive-row.cols-5 .flag-pill img,
  .adaptive-row.cols-6 .flag-pill img { width: 13px !important; height: 9px !important; }

  .bout-card { text-align: center; display: flex; flex-direction: column; align-items: center; }
  .photos { display: flex; align-items: flex-end; justify-content: center; gap: 5px; width: 100%; position: relative; }
  .fighter-slot {
    position: relative;
    width: 82px;
    height: 102px;
    background: linear-gradient(180deg, rgba(12,14,20,0.42) 0%, rgba(12,14,20,0.72) 100%);
    border: 1px solid rgba(255,255,255,0.52);
    overflow: hidden;
    flex-shrink: 0;
  }
  .fighter-slot img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    object-position: top center;
    display: block;
  }
  .flag-pill {
    position: absolute;
    bottom: 2px;
    left: 2px;
    display: inline-flex;
    align-items: center;
    box-shadow: 0 1px 4px rgba(0,0,0,0.65);
    border: 1px solid rgba(255,255,255,0.6);
    line-height: 0;
  }
  .fighter-slot.corner-b .flag-pill {
    left: auto;
    right: 2px;
  }
  .flag-pill img {
    width: 19px !important;
    height: 13px !important;
    object-fit: cover !important;
    display: block;
  }
  .hero-3col .flag-pill img,
  .featured-single .flag-pill img {
    width: 24px !important;
    height: 16px !important;
  }
  .flag-code {
    background: rgba(10,12,18,0.88);
    color: #fff;
    font-family: 'Inter', sans-serif;
    font-size: 7.5px;
    font-weight: 800;
    padding: 2px 4px;
    line-height: 1;
  }

  .bout-names {
    margin-top: 4px;
    font-size: 15.5px;
    font-weight: 800;
    text-transform: uppercase;
    letter-spacing: .02em;
    line-height: 1.02;
    color: var(--text-main);
    word-break: break-word;
    text-shadow: 0 1px 6px rgba(0,0,0,0.4);
  }
  .bout-names .x { color: var(--theme-accent); font-size: .78em; margin: 0 3px; font-weight: 800; font-style: italic; }
  .bout-div {
    margin-top: 1px;
    font-family: 'Barlow Condensed', sans-serif;
    font-size: 10px;
    font-weight: 700;
    text-transform: uppercase;
    color: var(--text-sub);
    letter-spacing: .06em;
  }
  .bout-div.title {
    color: #fde68a;
    background: rgba(180,83,9,.85);
    padding: 0 6px;
    border-radius: 3px;
    border: 1px solid rgba(251,191,36,.65);
    display: inline-block;
  }

  .band {
    background: #050507;
    color: #ffffff;
    text-align: center;
    padding: 5px 16px;
    margin: 6px 0;
    font-size: 16px;
    font-weight: 900;
    letter-spacing: .12em;
    text-transform: uppercase;
    border-top: 1px solid rgba(255,255,255,0.38);
    border-bottom: 1px solid rgba(255,255,255,0.38);
  }

  .footer-band {
    background: #050507;
    color: #ffffff;
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: center;
    padding: 10px 20px;
    margin: 8px 0 0;
    border-top: 1px solid rgba(255,255,255,0.38);
  }
  .footer-meta-left {
    font-family: 'Inter', sans-serif;
    font-size: 9.5px;
    font-weight: 700;
    letter-spacing: .10em;
    text-transform: uppercase;
    color: #cbd5e1;
  }
  .footer-date { font-size: 25px; font-weight: 900; letter-spacing: .06em; text-transform: uppercase; text-align: center; color: #ffffff; }
  .footer-loc { font-family: 'Inter', sans-serif; font-size: 9.5px; font-weight: 700; color: #cbd5e1; letter-spacing: .08em; text-transform: uppercase; text-align: right; }
  .footer-loc span { display: block; color: var(--theme-accent); font-size: 8.5px; margin-top: 2px; }

  .rank-tag {
    position: absolute;
    top: 2px;
    left: 2px;
    background: rgba(5,5,7,0.88);
    color: var(--theme-accent);
    border: 1px solid var(--theme-accent);
    border-radius: 3px;
    padding: 0 3px;
    font-family: 'Inter', sans-serif;
    font-size: 8px;
    font-weight: 800;
    line-height: 1.3;
  }
  .fighter-slot.corner-b .rank-tag { left: auto; right: 2px; }
  .rank-tag.champ { background: #d4af37; color: #0b0b0e; border-color: #0b0b0e; }


  /* ===== Official UFC / Paramount+ broadcast framing ===== */
  .broadcast-bar {
    display: flex; align-items: center; justify-content: space-between; gap: 14px;
    background: #000; color: #fff; padding: 10px 18px 9px;
    border-bottom: 3px solid #e10600;
  }
  .ufc-wordmark {
    font-size: 34px; font-weight: 900; font-style: italic; letter-spacing: .01em;
    line-height: .85; color: #fff; text-transform: uppercase;
  }
  .ufc-wordmark small { display: block; font-size: 8.5px; font-style: normal; font-weight: 800; letter-spacing: .34em; color: #c9ccd4; margin-top: 3px; }
  .broadcast-live { font-family: 'Inter', sans-serif; font-size: 9px; font-weight: 800; letter-spacing: .22em; color: #fff; text-transform: uppercase; text-align: center; }
  .broadcast-live b { color: #e10600; }
  .paramount-lockup { display: flex; align-items: center; gap: 8px; color: #fff; }
  .paramount-lockup svg { width: 34px; height: 34px; flex-shrink: 0; }
  .paramount-name { font-family: 'Inter', sans-serif; font-size: 17px; font-weight: 800; letter-spacing: .14em; line-height: 1; text-transform: uppercase; }
  .paramount-name small { display: block; font-size: 7.5px; font-weight: 700; letter-spacing: .30em; color: #c9ccd4; margin-top: 3px; }
  .sponsor-strip {
    display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap;
    background: #000; color: #e8eaef; padding: 9px 20px 11px;
    border-top: 1px solid rgba(255,255,255,.22);
    font-family: 'Inter', sans-serif; text-transform: uppercase;
  }
  .sponsor-strip .sp { font-size: 10.5px; font-weight: 800; letter-spacing: .10em; white-space: nowrap; }
  .sponsor-strip .sp.dim { color: #9aa0a8; font-weight: 700; }
  .sponsor-strip .sp .plus { color: #2f6bff; }
  /* Angled official-style photo frames with red/blue corners */
  .fighter-slot { border: 0; clip-path: polygon(0 0, calc(100% - 10px) 0, 100% 10px, 100% 100%, 0 100%); }
  .fighter-slot::after { content: ''; position: absolute; left: 0; right: 0; bottom: 0; height: 4px; z-index: 2; }
  .fighter-slot.corner-a::after { background: #e10600; }
  .fighter-slot.corner-b::after { background: #2f6bff; }
  .bout-names { font-style: italic; font-weight: 900; letter-spacing: .01em; }
  .band { border-left: 8px solid #e10600; border-right: 8px solid #2f6bff; letter-spacing: .20em; }
  .center-shield { border-bottom: 3px solid #e10600; clip-path: polygon(0 0, calc(100% - 14px) 0, 100% 14px, 100% 100%, 14px 100%, 0 calc(100% - 14px)); }
  .event-title { color: #fff; }
  .hero-3col .fighter-slot { width: 116px; height: 146px; }
  .hero-3col .bout-names { font-size: 24px; }
  .featured-single .fighter-slot { width: 128px; height: 160px; }
  .featured-single .bout-names { font-size: 27px; }
  .footer-date { font-style: italic; }

  /* ===== Reference bout-sheet: blue steel, center shield, script Paramount+ ===== */
  .top-shield-wrap { display: flex; flex-direction: column; align-items: center; padding: 0 18px; }
  .top-shield { background: #000; color: #fff; text-align: center; padding: 14px 34px 12px; min-width: 230px; box-shadow: 0 14px 34px rgba(0,0,0,.45); }
  .top-shield .shield-ufc { font-size: 56px; font-weight: 900; letter-spacing: .02em; line-height: .9; }
  .top-shield .shield-sub { font-size: 21px; font-weight: 800; letter-spacing: .30em; line-height: 1.1; margin-left: .30em; }
  .paramount-script { font-family: 'Great Vibes', 'Brush Script MT', cursive; font-size: 44px; line-height: 1; color: #fff; text-align: center; margin-top: 10px; text-shadow: 0 2px 12px rgba(0,0,0,.45); }
  .paramount-script .plus { font-family: 'Barlow Condensed', sans-serif; font-weight: 800; font-size: .62em; vertical-align: super; }
  .hero-center .center-shield { display: none; }
  .hero-main-label { font-size: 30px; font-weight: 900; letter-spacing: .04em; margin-top: 26px; }
  .hero-sub-meta { font-size: 11px; color: #d7e6f2; }
  .fighter-slot { clip-path: none; border: 1px solid rgba(255,255,255,.55); background: #0d2742; }
  .fighter-slot::after { display: none; }
  .fighter-slot.corner-b .flag-pill { left: 2px; right: auto; }
  .bout-names { font-style: normal; font-weight: 800; }
  .bout-names .x { color: #fff; font-style: normal; font-size: .72em; }
  .bout-div { color: #d7e6f2; font-size: 9px; letter-spacing: .10em; }
  .band { background: #000; border-left: 0; border-right: 0; border-top: 0; border-bottom: 0; font-size: 21px; letter-spacing: .10em; padding: 9px 16px; margin: 12px 0 4px; display: flex; align-items: center; justify-content: center; gap: 18px; }
  .band .paramount-script { font-size: 30px; margin-top: 0; text-transform: none; letter-spacing: 0; }
  .hero-3col { padding-top: 6px; }
  .hero-3col .fighter-slot { width: 140px; height: 176px; }
  .hero-3col .bout-names { font-size: 25px; }
  .featured-single .fighter-slot { width: 150px; height: 188px; }
  .footer-band { display: block; text-align: center; padding: 14px 20px 16px; margin-top: 14px; border-top: 0; }
  .footer-date { font-size: 40px; font-style: normal; letter-spacing: .05em; }
  .footer-meta-left, .footer-loc { text-align: center; margin-top: 4px; }
  .footer-loc span { color: #d7e6f2; }
  .sponsor-strip { display: none; }
  .broadcast-bar { display: none; }

  /* ===== Reference proportions (measured from official bout sheet) ===== */
  .poster { border: 2px solid rgba(255,255,255,.85); }
  .top-shield-wrap { padding-top: 10px; }
  .top-shield { min-width: 258px; padding: 16px 30px 14px; }
  .top-shield .shield-ufc { font-size: 82px; letter-spacing: .01em; }
  .top-shield .shield-sub { font-size: 27px; letter-spacing: .24em; margin-left: .24em; margin-top: 2px; }
  .paramount-script { font-size: 58px; margin-top: 12px; }
  .hero-3col { grid-template-columns: 1fr 210px 1fr; gap: 6px; padding: 10px 22px 4px; align-items: center; }
  .hero-center { min-width: 0; }
  .hero-main-label { font-size: 37px; line-height: 1.02; margin-top: 0; letter-spacing: .02em; }
  .hero-main-time { display: block; font-size: 34px; font-weight: 900; }
  .hero-sub-meta { display: none; }
  .hero-3col .fighter-slot { width: 132px; height: 168px; }
  .hero-3col .bout-names { font-size: 31px; margin-top: 7px; }
  .hero-3col .bout-div { font-size: 13px; }
  .featured-single .fighter-slot { width: 142px; height: 180px; }
  .featured-single .bout-names { font-size: 33px; }
  .adaptive-row { padding: 10px 20px 6px; gap: 14px; }
  .adaptive-row.cols-1 .fighter-slot, .adaptive-row.cols-2 .fighter-slot, .adaptive-row.cols-3 .fighter-slot { width: 96px; height: 122px; }
  .adaptive-row.cols-4 .fighter-slot { width: 86px; height: 110px; }
  .adaptive-row.cols-5 .fighter-slot { width: 68px; height: 88px; }
  .adaptive-row.cols-6 .fighter-slot { width: 56px; height: 72px; }
  .bout-names { font-size: 20px; margin-top: 6px; }
  .adaptive-row.cols-4 .bout-names { font-size: 19px; }
  .adaptive-row.cols-5 .bout-names { font-size: 16px; }
  .adaptive-row.cols-6 .bout-names { font-size: 14px; }
  .bout-div { font-size: 11.5px; margin-top: 2px; }
  .bout-div.title { background: transparent; border: 0; color: #fff; padding: 0; }
  .rank-tag { display: none; }
  .flag-pill { bottom: 0; left: 0; border: 0; box-shadow: 0 1px 5px rgba(0,0,0,.6); }
  .fighter-slot.corner-b .flag-pill { left: 0; right: auto; }
  .flag-pill img { width: 34px !important; height: 23px !important; }
  .hero-3col .flag-pill img, .featured-single .flag-pill img { width: 44px !important; height: 30px !important; }
  .adaptive-row.cols-5 .flag-pill img, .adaptive-row.cols-6 .flag-pill img { width: 24px !important; height: 16px !important; }
  .band { font-size: 30px; padding: 12px 16px; margin: 14px 0 6px; gap: 26px; letter-spacing: .06em; }
  .band .paramount-script { font-size: 42px; }
  .footer-band { padding: 16px 20px 18px; margin-top: 16px; }
  .footer-date { font-size: 52px; }
  .footer-meta-left { display: none; }
  .footer-loc { font-size: 11px; }

  /* ===== Fight Night vs Numbered variants (official references) ===== */
  .top-shield .shield-ufc, .band, .footer-date, .hero-main-label { font-family: 'Oswald', 'Barlow Condensed', sans-serif; }
  .variant-numbered .top-shield { background: linear-gradient(180deg, #e8c96a 0%, #c9a23f 100%); color: #141005; min-width: 300px; }
  .variant-numbered .top-shield .shield-ufc { font-size: 64px; font-weight: 700; letter-spacing: .03em; }
  .shield-presented { font-family: 'Inter', sans-serif; font-size: 10px; font-weight: 800; letter-spacing: .28em; margin-bottom: 4px; }
  .band { border: 1.5px solid rgba(255,255,255,.85); border-radius: 5px; margin-left: 16px; margin-right: 16px; }
  .fighter-slot.corner-b .flag-pill { left: auto; right: 0; }
  .footer-band { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; }
  .footer-side { font-family: 'Inter', sans-serif; font-size: 12px; font-weight: 800; letter-spacing: .08em; text-transform: uppercase; color: #fff; }
  .footer-side.left { text-align: left; }
  .footer-side.right { text-align: right; }
  .footer-loc { text-align: right; }

  /* Header is ONE element: shield + Paramount+ + label between main and co-main */
  .hero-3col { align-items: start; padding-top: 14px; }
  .hero-center .top-shield-wrap { padding: 0; width: 100%; }
  .hero-center .top-shield { min-width: 0; width: 100%; padding: 12px 10px 10px; }
  .hero-center .top-shield .shield-ufc { font-size: 66px; }
  .hero-center .top-shield .shield-sub { font-size: 19px; letter-spacing: .22em; margin-left: .22em; }
  .variant-numbered .hero-center .top-shield { min-width: 0; }
  .variant-numbered .hero-center .top-shield .shield-ufc { font-size: 52px; }
  .hero-center .paramount-script { font-size: 46px; margin-top: 24px; }
  .hero-main-label { margin-top: 10px; font-size: 32px; }
  .hero-main-time { font-size: 30px; }
  .featured-single .top-shield-wrap { width: 260px; }

  /* Always black background, white lettering, taller sheet */
  .poster { background-color: #050505; }
  .poster-inner { min-height: 0; }
  .footer-band { margin-top: 16px; }
  .variant-numbered .top-shield { background: #000; color: #fff; }
  .top-shield { background: #000; color: #fff; }
  .bout-names, .bout-div, .hero-main-label, .paramount-script { color: #fff; }

  /* Fit exactly to fight count; names never break mid-word */
  .bout-names { white-space: nowrap; word-break: normal; overflow: visible; }
  .adaptive-row.cols-4 .bout-names { font-size: 16.5px; letter-spacing: 0; }
  .adaptive-row.cols-3 .bout-names { font-size: 19px; }
  .adaptive-row.cols-5 .bout-names { font-size: 14px; }
  .adaptive-row.cols-6 .bout-names { font-size: 12.5px; }
  .hero-3col .bout-names { font-size: 28px; white-space: nowrap; }
  .adaptive-row { padding-bottom: 2px; }

  @media print {
    body { background: #fff; }
    .toolbar { display: none !important; }
    .sheet-wrap { padding: 0; }
    .poster { box-shadow: none; max-width: none; zoom: .78; }
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div class="theme-picker">
      <span><strong>${lblPick}</strong></span>
      <button type="button" class="btn-random" onclick="randomizeTheme()">🎲 ${lblRandom}</button>
      ${POSTER_THEMES.map(
        (t) => `<button type="button" class="theme-dot ${t.id === initialTheme.id ? 'active' : ''}" data-theme="${t.id}" onclick="applyTheme('${t.id}')">
          <span class="swatch" style="background:${t.accent}"></span>${lang === 'en' ? t.labelEn : t.label}
        </button>`,
      ).join('')}
      <label class="custom-color">
        <span>${lang === 'en' ? 'Custom:' : 'Cor:'}</span>
        <input type="color" value="${initialTheme.accent}" oninput="applyCustomColor(this.value)" />
      </label>
      <label class="btn-upload">
        🖼️ ${lblUpload}
        <input type="file" accept="image/*" hidden onchange="uploadCustomBg(this)" />
      </label>
      <div id="userBgList" class="user-bg-list"></div>
    </div>
    <div class="toolbar-actions">
      <button class="btn-close" onclick="window.close()">${lblClose}</button>
      <button class="btn-print" onclick="window.print()">${lblPrint}</button>
    </div>
  </div>

  <div class="sheet-wrap">
    <div class="poster">
      <div class="poster-custom-bg" id="posterCustomBg"></div>
      <div class="poster-art" id="posterArt">${allArtworks[initialTheme.id]}</div>
      <div class="poster-inner ${isFightNight ? 'variant-fn' : 'variant-numbered'}">
        <div class="broadcast-bar">
          <div class="ufc-wordmark">UFC<small>Ultimate Fighting Championship</small></div>
          <div class="broadcast-live"><b>●</b> Ao vivo &nbsp;·&nbsp; ${this.esc(dateBadge)}</div>
          <div class="paramount-lockup">
            <svg viewBox="0 0 48 48" aria-hidden="true"><path d="M8 34 L19 16 L24 24 L29 13 L40 34 Z" fill="#fff"/><g fill="#fff"></g></svg>
            <div class="paramount-name">Paramount+<small>Streaming ao vivo</small></div>
          </div>
        </div>

        ${featured.length >= 2 ? `
        <header class="hero-3col">
          ${this.renderBout(featured[0], lang)}
          <div class="hero-center">
        <div class="top-shield-wrap">
          <div class="top-shield">
            <div class="shield-ufc">UFC</div>
          </div>
          <div class="paramount-script">Paramount<span class="plus">+</span></div>
        </div>
            <div class="hero-main-label">${lblMain}<span class="hero-main-time">${lblMainTime}</span></div>
            <div class="hero-sub-meta">${this.esc(card.city || card.country || '')}</div>
          </div>
          ${this.renderBout(featured[1], lang)}
        </header>
        ` : `
        <header class="featured-single">
          <div class="hero-center" style="min-width:240px;">
        <div class="top-shield-wrap">
          <div class="top-shield">
            <div class="shield-ufc">UFC</div>
          </div>
          <div class="paramount-script">Paramount<span class="plus">+</span></div>
        </div>
            <div class="hero-main-label">${lblMain}<span class="hero-main-time">${lblMainTime}</span></div>
          </div>
          ${featured.length === 1 ? this.renderBout(featured[0], lang) : ''}
        </header>
        `}

        ${this.renderSingleLineSection(mainRest, lang)}

        ${prelims.length ? `<div class="band"><span>${lblPrelims}</span><span class="paramount-script">Paramount<span class="plus">+</span></span></div>${this.renderSingleLineSection(prelims, lang)}` : ''}
        ${early.length ? `<div class="band">${lblEarly}</div>${this.renderSingleLineSection(early, lang)}` : ''}

        <footer class="footer-band">
          <div class="footer-side left">${isFightNight ? 'Paramount+' : 'crypto.com'}</div>
          <div class="footer-date">${this.esc(dateBadge)}</div>
          <div class="footer-loc">
            ${this.esc(locationLine || 'LOCAL A DEFINIR')}
            <span>${isFightNight ? 'AO VIVO NO PARAMOUNT+' : 'PARAMOUNT+'}</span>
          </div>
        </footer>
        <div class="sponsor-strip">
          <span class="sp">Paramount<span class="plus">+</span></span>
          <span class="sp dim">Bud Light</span>
          <span class="sp dim">crypto.com</span>
          <span class="sp dim">Stake.us</span>
          <span class="sp dim">Intuit TurboTax</span>
          <span class="sp">UFC Fight Pass</span>
        </div>
      </div>
    </div>
  </div>

  <script>
    const THEMES = ${themesJson};
    const ARTWORKS = ${artworksJson};
    const STORAGE_BGS = 'ua-poster-user-bgs';
    const STORAGE_ACTIVE_BG = 'ua-poster-active-user-bg';
    let currentThemeId = '${initialTheme.id}';
    let activeUserBgId = null;

    function loadUserBgs() {
      try {
        return JSON.parse(localStorage.getItem(STORAGE_BGS) || '[]');
      } catch { return []; }
    }

    function saveUserBgs(list) {
      try {
        localStorage.setItem(STORAGE_BGS, JSON.stringify(list));
      } catch (e) {
        alert('${lang === 'en' ? 'Image too large for browser storage. Try a smaller image.' : 'Imagem muito grande para salvar no navegador. Use uma imagem menor.'}');
      }
    }

    function clearUserBgVisual() {
      activeUserBgId = null;
      localStorage.removeItem(STORAGE_ACTIVE_BG);
      const customEl = document.getElementById('posterCustomBg');
      const artEl = document.getElementById('posterArt');
      if (customEl) { customEl.style.display = 'none'; customEl.style.backgroundImage = ''; }
      if (artEl) artEl.style.display = 'block';
      renderUserBgList();
    }

    function applyUserBg(bg) {
      if (!bg) return;
      activeUserBgId = bg.id;
      localStorage.setItem(STORAGE_ACTIVE_BG, bg.id);
      const r = document.documentElement.style;
      r.setProperty('--poster-base', '#090a0f');
      r.setProperty('--text-main', '#ffffff');
      r.setProperty('--text-sub', '#e2e8f0');
      r.setProperty('--divider', 'rgba(255,255,255,0.28)');
      const customEl = document.getElementById('posterCustomBg');
      const artEl = document.getElementById('posterArt');
      if (customEl) {
        customEl.style.backgroundImage = 'url("' + bg.dataUrl + '")';
        customEl.style.display = 'block';
      }
      if (artEl) artEl.style.display = 'none';
      document.querySelectorAll('.theme-dot').forEach(b => b.classList.remove('active'));
      renderUserBgList();
    }

    function uploadCustomBg(input) {
      const file = input.files && input.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = function(ev) {
        const dataUrl = ev.target && ev.target.result;
        if (!dataUrl) return;
        const list = loadUserBgs();
        const item = {
          id: 'ubg-' + Date.now(),
          name: file.name.replace(/\.[^.]+$/, '').slice(0, 14) || 'Meu Fundo',
          dataUrl: dataUrl
        };
        list.unshift(item);
        if (list.length > 5) list.length = 5;
        saveUserBgs(list);
        applyUserBg(item);
      };
      reader.readAsDataURL(file);
      input.value = '';
    }

    function deleteUserBg(id, ev) {
      ev.stopPropagation();
      const list = loadUserBgs().filter(x => x.id !== id);
      saveUserBgs(list);
      if (activeUserBgId === id) {
        applyTheme(currentThemeId);
      } else {
        renderUserBgList();
      }
    }

    function renderUserBgList() {
      const host = document.getElementById('userBgList');
      if (!host) return;
      const list = loadUserBgs();
      host.innerHTML = list.map(bg =>
        '<span class="user-bg-chip ' + (bg.id === activeUserBgId ? 'active' : '') + '" onclick="selectUserBg(\\'' + bg.id + '\\')">' +
          '<img class="user-bg-thumb" src="' + bg.dataUrl + '" />' +
          '<span>' + bg.name.replace(/</g, '&lt;') + '</span>' +
          '<button type="button" class="user-bg-del" title="Remover" onclick="deleteUserBg(\\'' + bg.id + '\\', event)">×</button>' +
        '</span>'
      ).join('');
    }

    function selectUserBg(id) {
      const bg = loadUserBgs().find(x => x.id === id);
      if (bg) applyUserBg(bg);
    }

    function applyTheme(id) {
      const t = THEMES.find(x => x.id === id);
      if (!t) return;
      clearUserBgVisual();
      currentThemeId = id;
      const r = document.documentElement.style;
      r.setProperty('--theme-accent', t.accent);
      r.setProperty('--theme-secondary', t.secondary);
      r.setProperty('--poster-bg', t.bgGradient);
      r.setProperty('--poster-base', t.bgBase);
      r.setProperty('--text-main', t.textMain);
      r.setProperty('--text-sub', t.textSub);
      r.setProperty('--divider', t.divider);
      const artEl = document.getElementById('posterArt');
      if (artEl && ARTWORKS[id]) artEl.innerHTML = ARTWORKS[id];
      document.querySelectorAll('.theme-dot').forEach(b => b.classList.toggle('active', b.dataset.theme === id));
    }

    function randomizeTheme() {
      const others = THEMES.filter(x => x.id !== currentThemeId);
      const pick = others[Math.floor(Math.random() * others.length)] || THEMES[0];
      applyTheme(pick.id);
    }

    function applyCustomColor(hex) {
      clearUserBgVisual();
      const r = document.documentElement.style;
      r.setProperty('--theme-accent', hex);
      r.setProperty('--theme-secondary', hex);
      r.setProperty('--poster-bg', 'radial-gradient(circle at 50% 8%, ' + hex + '3a, transparent 55%), radial-gradient(circle at 85% 90%, ' + hex + '22, transparent 48%), linear-gradient(180deg, #0b0d13 0%, #12151f 55%, #08090e 100%)');
      r.setProperty('--poster-base', '#0b0d13');
      r.setProperty('--text-main', '#f8fafc');
      r.setProperty('--text-sub', '#cbd5e1');
      r.setProperty('--divider', hex + '44');
      document.querySelectorAll('.theme-dot').forEach(b => b.classList.remove('active'));
    }

    (function initUserBgs() {
      renderUserBgList();
      const activeId = localStorage.getItem(STORAGE_ACTIVE_BG);
      if (activeId) {
        const bg = loadUserBgs().find(x => x.id === activeId);
        if (bg) applyUserBg(bg);
      }
    })();
  </script>
</body>
</html>`;
  }

  private renderDesignerArtwork(theme: PosterTheme, cardName: string): string {
    const wm = this.esc((cardName || 'UFC').toUpperCase());
    const oct = (cx: number, cy: number, r: number): string => {
      const pts: string[] = [];
      for (let i = 0; i < 8; i++) {
        const a = (Math.PI / 8) + (i * Math.PI) / 4;
        pts.push(`${(cx + r * Math.cos(a)).toFixed(1)},${(cy + r * Math.sin(a)).toFixed(1)}`);
      }
      return pts.join(' ');
    };

    switch (theme.artStyle) {



      case 'rays': {
        const rays: string[] = [];
        for (let i = 0; i < 28; i++) {
          const a = (i / 28) * Math.PI * 2;
          const a2 = a + 0.075;
          const R = 980;
          rays.push(`<polygon points="400,300 ${400 + R * Math.cos(a)},${300 + R * Math.sin(a)} ${400 + R * Math.cos(a2)},${300 + R * Math.sin(a2)}" fill="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" fill-opacity="${i % 2 ? 0.16 : 0.10}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${rays.join('')}
          <polygon points="${oct(400, 300, 120)}" fill="#000000" fill-opacity="0.35"/>
        </svg>`;
      }

      case 'lasers': {
        const beams: string[] = [];
        for (let i = 0; i < 16; i++) {
          const x1 = i % 2 ? -40 : 840; const y1 = 60 + i * 68;
          const x2 = i % 2 ? 840 : -40; const y2 = y1 + (i % 3 - 1) * 320;
          beams.push(`<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" stroke-opacity="${0.34 + (i % 4) * 0.13}" stroke-width="${i % 4 === 0 ? 5 : 2.2}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${beams.join('')}
          <polygon points="400,90 700,560 400,1030 100,560" fill="none" stroke="#ffffff" stroke-opacity="0.20" stroke-width="2"/>
        </svg>`;
      }

      case 'speedlines': {
        const lines: string[] = [];
        for (let i = 0; i < 72; i++) {
          const a = (i / 72) * Math.PI * 2;
          const r1 = 210 + (i % 5) * 46; const r2 = r1 + 190 + (i % 4) * 90;
          lines.push(`<line x1="${400 + r1 * Math.cos(a)}" y1="${560 + r1 * Math.sin(a)}" x2="${400 + r2 * Math.cos(a)}" y2="${560 + r2 * Math.sin(a)}" stroke="${i % 5 === 0 ? 'var(--theme-secondary)' : '#ffffff'}" stroke-opacity="${0.16 + (i % 4) * 0.10}" stroke-width="${i % 5 === 0 ? 4 : 2}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${lines.join('')}</svg>`;
      }

      case 'cracks': {
        const cracks: string[] = [];
        const hubs: Array<[number, number]> = [[180, 240], [640, 420], [330, 780], [700, 950]];
        hubs.forEach(([hx, hy], h) => {
          for (let i = 0; i < 11; i++) {
            const a = (i / 11) * Math.PI * 2 + h;
            const mx = hx + 90 * Math.cos(a + 0.3); const my = hy + 90 * Math.sin(a + 0.3);
            const ex = hx + (190 + (i % 4) * 55) * Math.cos(a); const ey = hy + (190 + (i % 4) * 55) * Math.sin(a);
            cracks.push(`<path d="M${hx},${hy} L${mx},${my} L${ex},${ey}" fill="none" stroke="${i % 3 ? 'var(--theme-accent)' : '#ffffff'}" stroke-opacity="${0.30 + (i % 4) * 0.11}" stroke-width="1.8"/>`);
          }
          cracks.push(`<polygon points="${oct(hx, hy, 46)}" fill="none" stroke="#ffffff" stroke-opacity="0.35" stroke-width="1.6"/>`);
          cracks.push(`<polygon points="${oct(hx, hy, 96)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.24" stroke-width="1.4" stroke-dasharray="26 14"/>`);
        });
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${cracks.join('')}</svg>`;
      }

      case 'topo': {
        const rings: string[] = [];
        for (let i = 0; i < 13; i++) {
          const r = 60 + i * 58;
          rings.push(`<path d="M${400 - r},560 C${400 - r},${560 - r * 0.72} ${400 - r * 0.4},${560 - r} 400,${560 - r} C${400 + r * 0.55},${560 - r} ${400 + r},${560 - r * 0.55} ${400 + r},560 C${400 + r},${560 + r * 0.7} ${400 + r * 0.35},${560 + r} 400,${560 + r} C${400 - r * 0.6},${560 + r} ${400 - r},${560 + r * 0.6} ${400 - r},560 Z" fill="none" stroke="${i % 3 === 0 ? 'var(--theme-secondary)' : 'var(--theme-accent)'}" stroke-opacity="${0.42 - i * 0.024}" stroke-width="2"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${rings.join('')}</svg>`;
      }

      case 'circuit': {
        const traces: string[] = [];
        for (let i = 0; i < 22; i++) {
          const x = (i * 149) % 760; const y = (i * 223) % 1060;
          const dx = 90 + (i % 4) * 55; const dy = (i % 2 ? 1 : -1) * (60 + (i % 3) * 45);
          traces.push(`<path d="M${x},${y} L${x + dx},${y} L${x + dx},${y + dy} L${x + dx + 70},${y + dy}" fill="none" stroke="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" stroke-opacity="${0.30 + (i % 4) * 0.11}" stroke-width="2.4"/>`);
          traces.push(`<rect x="${x + dx + 64}" y="${y + dy - 6}" width="12" height="12" fill="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" fill-opacity="0.75" transform="rotate(45 ${x + dx + 70} ${y + dy})"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${traces.join('')}
          <polygon points="${oct(400, 560, 190)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.34" stroke-width="2.5"/>
        </svg>`;
      }

      case 'aurora':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <linearGradient id="aur1" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="var(--theme-accent)" stop-opacity="0.55"/><stop offset="100%" stop-color="var(--theme-accent)" stop-opacity="0"/></linearGradient>
            <linearGradient id="aur2" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="var(--theme-secondary)" stop-opacity="0.50"/><stop offset="100%" stop-color="var(--theme-secondary)" stop-opacity="0"/></linearGradient>
          </defs>
          <path d="M-40,120 C200,20 420,260 640,120 C740,55 810,90 850,60 L850,430 C620,540 380,300 140,430 C40,485 -10,450 -40,470 Z" fill="url(#aur1)"/>
          <path d="M-40,300 C220,190 460,430 680,290 C770,232 820,262 850,240 L850,600 C600,700 360,470 120,590 C30,635 -15,605 -40,620 Z" fill="url(#aur2)"/>
          <path d="M-40,760 C240,650 480,890 850,720 L850,1120 L-40,1120 Z" fill="var(--theme-accent)" fill-opacity="0.10"/>
        </svg>`;

      case 'flames': {
        const tongues: string[] = [];
        for (let i = 0; i < 15; i++) {
          const x = i * 58 - 20; const h = 300 + (i % 5) * 95;
          tongues.push(`<path d="M${x},1120 C${x + 8},${1120 - h * 0.55} ${x + 46},${1120 - h * 0.72} ${x + 30},${1120 - h} C${x + 62},${1120 - h * 0.66} ${x + 66},${1120 - h * 0.4} ${x + 62},1120 Z" fill="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" fill-opacity="${0.20 + (i % 4) * 0.09}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          ${tongues.join('')}
          <path d="M-40,180 C200,90 420,300 640,170 C740,112 810,150 850,120 L850,-40 L-40,-40 Z" fill="var(--theme-secondary)" fill-opacity="0.22"/>
        </svg>`;
      }

      case 'liquid':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs><linearGradient id="chrome" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#ffffff" stop-opacity="0.85"/><stop offset="35%" stop-color="var(--theme-accent)" stop-opacity="0.55"/>
            <stop offset="65%" stop-color="#1a2030" stop-opacity="0.75"/><stop offset="100%" stop-color="var(--theme-secondary)" stop-opacity="0.65"/>
          </linearGradient></defs>
          <path d="M-60,300 C140,120 300,420 520,260 C680,145 780,260 860,190 L860,-60 L-60,-60 Z" fill="url(#chrome)" fill-opacity="0.55"/>
          <path d="M-60,860 C160,720 340,1010 560,860 C700,765 800,880 860,830 L860,1180 L-60,1180 Z" fill="url(#chrome)" fill-opacity="0.48"/>
        </svg>`;

      case 'prism': {
        const shards: string[] = [];
        const cols = ['#f472b6', '#22d3ee', '#a3e635', '#facc15', '#a855f7', '#38bdf8'];
        for (let i = 0; i < 30; i++) {
          const x = (i * 167) % 800; const y = (i * 293) % 1120; const w = 90 + (i % 5) * 55;
          shards.push(`<polygon points="${x},${y} ${x + w},${y + 40} ${x + 30},${y + w}" fill="${cols[i % cols.length]}" fill-opacity="${0.13 + (i % 4) * 0.07}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          ${shards.join('')}
          <polygon points="400,120 640,560 400,1000 160,560" fill="none" stroke="#ffffff" stroke-opacity="0.22" stroke-width="2"/>
          <polygon points="400,240 540,560 400,880 260,560" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.30" stroke-width="2"/>
        </svg>`;
      }

      case 'nebula': {
        const stars: string[] = [];
        for (let i = 0; i < 140; i++) {
          const x = (i * 137) % 800; const y = (i * 251) % 1120;
          stars.push(``);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="neb1" cx="30%" cy="26%" r="46%"><stop offset="0%" stop-color="var(--theme-accent)" stop-opacity="0.55"/><stop offset="100%" stop-color="var(--theme-accent)" stop-opacity="0"/></radialGradient>
            <radialGradient id="neb2" cx="74%" cy="66%" r="50%"><stop offset="0%" stop-color="var(--theme-secondary)" stop-opacity="0.48"/><stop offset="100%" stop-color="var(--theme-secondary)" stop-opacity="0"/></radialGradient>
            <radialGradient id="neb3" cx="55%" cy="92%" r="42%"><stop offset="0%" stop-color="#ec4899" stop-opacity="0.40"/><stop offset="100%" stop-color="#ec4899" stop-opacity="0"/></radialGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#neb1)"/><rect width="800" height="1120" fill="url(#neb2)"/><rect width="800" height="1120" fill="url(#neb3)"/>
          <path d="M400,560 m-260,0 a260,150 0 1,0 520,0 a260,150 0 1,0 -520,0" fill="none" stroke="#ffffff" stroke-opacity="0.14" stroke-width="2" transform="rotate(-18 400 560)"/>
          ${stars.join('')}
        </svg>`;
      }

      case 'lightning':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M520,-20 L380,330 L470,330 L300,700 L560,300 L455,300 L620,-20 Z" fill="var(--theme-accent)" fill-opacity="0.75"/>
          <path d="M180,180 L110,420 L165,420 L60,700 L270,400 L200,400 L290,180 Z" fill="var(--theme-secondary)" fill-opacity="0.55"/>
          <path d="M720,560 L650,790 L705,790 L610,1040 L800,760 L735,760 L810,560 Z" fill="#ffffff" fill-opacity="0.45"/>
          <path d="M0,980 C200,900 420,1040 800,940 L800,1120 L0,1120 Z" fill="var(--theme-secondary)" fill-opacity="0.16"/>
        </svg>`;

      case 'marble': {
        const veins: string[] = [];
        for (let i = 0; i < 14; i++) {
          const y = i * 86;
          veins.push(`<path d="M-40,${y} C180,${y + 70} 340,${y - 50} 560,${y + 40} C680,${y + 85} 780,${y + 10} 850,${y + 55}" fill="none" stroke="${i % 3 ? 'var(--theme-accent)' : '#ffffff'}" stroke-opacity="${0.16 + (i % 4) * 0.08}" stroke-width="${i % 4 === 0 ? 3 : 1.4}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M-60,420 C220,300 480,560 860,380 L860,560 C520,720 220,520 -60,640 Z" fill="#ffffff" fill-opacity="0.05"/>
          ${veins.join('')}
        </svg>`;
      }

      case 'swirl': {
        const rings: string[] = [];
        for (let i = 0; i < 12; i++) {
          rings.push(``);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${rings.join('')}</svg>`;
      }

      case 'glitch': {
        const bars: string[] = [];
        for (let i = 0; i < 34; i++) {
          const y = (i * 97) % 1120; const x = (i * 211) % 620; const w = 90 + (i % 6) * 55;
          bars.push(`<rect x="${x}" y="${y}" width="${w}" height="${5 + (i % 4) * 5}" fill="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" fill-opacity="${0.30 + (i % 4) * 0.13}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <text x="396" y="610" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="260" font-weight="900" font-style="italic" fill="var(--theme-secondary)" fill-opacity="0.20">UFC</text>
          <text x="404" y="610" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="260" font-weight="900" font-style="italic" fill="var(--theme-accent)" fill-opacity="0.20">UFC</text>
          ${bars.join('')}
        </svg>`;
      }

      case 'kaleido': {
        const parts: string[] = [];
        for (let k = 0; k < 8; k++) {
          parts.push(`<g transform="rotate(${k * 45} 400 560)">
            <polygon points="400,560 470,300 400,180 330,300" fill="${k % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" fill-opacity="0.20"/>
            <polygon points="400,560 520,430 470,340" fill="#ffffff" fill-opacity="0.07"/>
          </g>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          ${parts.join('')}
          <polygon points="${oct(400, 560, 120)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.45" stroke-width="2.5"/>
          <polygon points="${oct(400, 560, 430)}" fill="none" stroke="#ffffff" stroke-opacity="0.12" stroke-width="2"/>
        </svg>`;
      }

      case 'octagon-pattern': {
        const cells: string[] = [];
        for (let row = 0; row < 7; row++) {
          for (let col = 0; col < 5; col++) {
            const cx = 70 + col * 165 + (row % 2 ? 82 : 0);
            const cy = 80 + row * 165;
            cells.push(`<polygon points="${oct(cx, cy, 78)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="${row % 2 ? 0.16 : 0.26}" stroke-width="2"/>`);
            cells.push(`<polygon points="${oct(cx, cy, 58)}" fill="var(--theme-secondary)" fill-opacity="0.05"/>`);
          }
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          ${cells.join('')}
          <polygon points="-60,760 860,240 860,330 -60,850" fill="#ffffff" fill-opacity="0.05"/>
          <polygon points="-60,880 860,380 860,420 -60,920" fill="var(--theme-accent)" fill-opacity="0.10"/>
        </svg>`;
      }

      case 'graffiti': {
        const dots: string[] = [];
        for (let i = 0; i < 90; i++) {
          const x = (i * 173) % 800; const y = (i * 257) % 1120; const r = 2 + (i % 5);
          dots.push(``);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M-40,180 C160,60 320,300 520,170 C660,80 780,160 850,110 L850,-40 L-40,-40 Z" fill="var(--theme-accent)" fill-opacity="0.30"/>
          <path d="M-40,980 C180,860 340,1080 560,950 C690,875 790,950 850,910 L850,1160 L-40,1160 Z" fill="var(--theme-secondary)" fill-opacity="0.24"/>
          <path d="M60,520 l90,-26 l-18,34 l70,-12 l-52,44 l64,6 l-96,30 l22,-36 l-76,16 l40,-34 Z" fill="#ffffff" fill-opacity="0.14"/>
          <path d="M620,640 l90,-26 l-18,34 l70,-12 l-52,44 l64,6 l-96,30 l22,-36 l-76,16 l40,-34 Z" fill="var(--theme-accent)" fill-opacity="0.30"/>
          ${dots.join('')}
          <text x="400" y="600" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="230" font-weight="900" font-style="italic" fill="#ffffff" fill-opacity="0.06" letter-spacing="4" transform="rotate(-8 400 600)">UFC</text>
        </svg>`;
      }

      case 'dunes':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M0,760 C220,640 420,820 800,680 L800,1120 L0,1120 Z" fill="var(--theme-accent)" fill-opacity="0.20"/>
          <path d="M0,880 C260,760 520,960 800,830 L800,1120 L0,1120 Z" fill="var(--theme-secondary)" fill-opacity="0.18"/>
          <path d="M0,1010 C300,910 560,1080 800,990 L800,1120 L0,1120 Z" fill="#000000" fill-opacity="0.35"/>
          <path d="M0,760 C220,640 420,820 800,680" fill="none" stroke="var(--theme-secondary)" stroke-opacity="0.45" stroke-width="2.5"/>
        </svg>`;

      case 'waves':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M0,700 C140,620 260,780 400,700 C540,620 660,780 800,700 L800,1120 L0,1120 Z" fill="var(--theme-accent)" fill-opacity="0.20"/>
          <path d="M0,800 C140,720 260,880 400,800 C540,720 660,880 800,800 L800,1120 L0,1120 Z" fill="var(--theme-secondary)" fill-opacity="0.18"/>
          <path d="M0,910 C140,830 260,990 400,910 C540,830 660,990 800,910 L800,1120 L0,1120 Z" fill="#000000" fill-opacity="0.32"/>
          <path d="M0,700 C140,620 260,780 400,700 C540,620 660,780 800,700" fill="none" stroke="#ffffff" stroke-opacity="0.30" stroke-width="2.5"/>
        </svg>`;

      case 'neon-grid': {
        const lines: string[] = [];
        for (let i = 0; i <= 10; i++) lines.push(`<line x1="${i * 80}" y1="1120" x2="${400 + (i - 5) * 46}" y2="640" stroke="var(--theme-accent)" stroke-opacity="0.28" stroke-width="1.6"/>`);
        for (let i = 0; i < 7; i++) { const y = 660 + i * i * 11; lines.push(`<line x1="0" y1="${y}" x2="800" y2="${y}" stroke="var(--theme-secondary)" stroke-opacity="0.24" stroke-width="1.6"/>`); }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          ${lines.join('')}
        </svg>`;
      }

      case 'shards': {
        const tris: string[] = [];
        for (let i = 0; i < 26; i++) {
          const x = (i * 211) % 800; const y = (i * 331) % 1120; const w = 60 + (i % 5) * 34;
          tris.push(`<polygon points="${x},${y} ${x + w},${y + 26} ${x + 18},${y + w}" fill="${i % 2 ? 'var(--theme-accent)' : 'var(--theme-secondary)'}" fill-opacity="${0.08 + (i % 4) * 0.05}"/>`);
        }
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">${tris.join('')}</svg>`;
      }

      case 'brush':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M-40,240 L620,60 L700,120 L40,330 Z" fill="var(--theme-accent)" fill-opacity="0.22"/>
          <path d="M-40,360 L520,210 L580,262 L20,440 Z" fill="var(--theme-secondary)" fill-opacity="0.18"/>
          <path d="M840,760 L220,960 L150,890 L780,670 Z" fill="var(--theme-accent)" fill-opacity="0.20"/>
          <path d="M840,900 L330,1060 L280,1000 L790,830 Z" fill="var(--theme-secondary)" fill-opacity="0.16"/>
          <polygon points="${oct(400, 560, 300)}" fill="none" stroke="#ffffff" stroke-opacity="0.08" stroke-width="2"/>
        </svg>`;

      case 'skyline': {
        const buildings: string[] = [];
        const heights = [180, 260, 150, 320, 210, 360, 170, 290, 230, 330, 160, 250];
        heights.forEach((h, i) => {
          buildings.push(`<rect x="${i * 68}" y="${1120 - h}" width="58" height="${h}" fill="#000000" fill-opacity="0.55"/>`);
          for (let wnd = 0; wnd < 6; wnd++) {
            buildings.push(`<rect x="${i * 68 + 10 + (wnd % 3) * 16}" y="${1120 - h + 18 + Math.floor(wnd / 3) * 34}" width="8" height="11" fill="var(--theme-secondary)" fill-opacity="0.55"/>`);
          }
        });
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          ${buildings.join('')}
        </svg>`;
      }

      case 'themed':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <polygon points="-60,300 420,0 520,0 -60,430" fill="var(--theme-accent)" fill-opacity="0.14"/>
          <polygon points="-60,470 560,0 600,0 -60,540" fill="var(--theme-secondary)" fill-opacity="0.12"/>
          <polygon points="860,700 380,1120 300,1120 860,820" fill="var(--theme-accent)" fill-opacity="0.12"/>
          <polygon points="860,880 520,1120 470,1120 860,960" fill="var(--theme-secondary)" fill-opacity="0.10"/>
          <polygon points="${oct(400, 300, 255)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.20" stroke-width="2"/>
          <polygon points="${oct(400, 300, 208)}" fill="none" stroke="#ffffff" stroke-opacity="0.10" stroke-width="1.2" stroke-dasharray="10 7"/>
          <polygon points="${oct(400, 830, 335)}" fill="none" stroke="var(--theme-secondary)" stroke-opacity="0.12" stroke-width="2"/>
          <text x="400" y="1090" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="190" font-weight="900" font-style="italic" fill="#ffffff" fill-opacity="0.05" letter-spacing="6">UFC</text>
        </svg>`;

      case 'ufc-official':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <linearGradient id="corner-split" x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stop-color="#9fd0f5" stop-opacity="0.16"/>
              <stop offset="42%" stop-color="#e10600" stop-opacity="0"/>
              <stop offset="58%" stop-color="#2f6bff" stop-opacity="0"/>
              <stop offset="100%" stop-color="#000000" stop-opacity="0.22"/>
            </linearGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#corner-split)"/>
          <polygon points="${oct(400, 300, 250)}" fill="none" stroke="#ffffff" stroke-opacity="0.13" stroke-width="2"/>
          <polygon points="${oct(400, 300, 205)}" fill="none" stroke="#ffffff" stroke-opacity="0.16" stroke-width="1.4" stroke-dasharray="10 7"/>
          <polygon points="${oct(400, 820, 330)}" fill="none" stroke="#ffffff" stroke-opacity="0.06" stroke-width="2"/>
          <text x="400" y="1085" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="190" font-weight="900" font-style="italic" fill="#ffffff" fill-opacity="0.05" letter-spacing="6">UFC</text>
        </svg>`;

      case 'fn-arena-perspective':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="top-pink" cx="50%" cy="6%" r="55%">
              <stop offset="0%" stop-color="#f472b6" stop-opacity="0.48"/>
              <stop offset="45%" stop-color="#6366f1" stop-opacity="0.20"/>
              <stop offset="100%" stop-color="#0f172a" stop-opacity="0"/>
            </radialGradient>
            <linearGradient id="red-haze" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#dc2626" stop-opacity="0.32"/>
              <stop offset="100%" stop-color="#dc2626" stop-opacity="0"/>
            </linearGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#top-pink)"/>
          <polygon points="0,240 480,360 360,640 0,560" fill="url(#red-haze)"/>
          <g stroke="#ffffff" stroke-opacity="0.09" stroke-width="1">
            <line x1="400" y1="210" x2="0" y2="0"/><line x1="400" y1="210" x2="200" y2="0"/>
            <line x1="400" y1="210" x2="600" y2="0"/><line x1="400" y1="210" x2="800" y2="0"/>
            <line x1="400" y1="210" x2="0" y2="380"/><line x1="400" y1="210" x2="800" y2="380"/>
            <line x1="400" y1="210" x2="0" y2="760"/><line x1="400" y1="210" x2="800" y2="760"/>
            <line x1="400" y1="210" x2="120" y2="1120"/><line x1="400" y1="210" x2="680" y2="1120"/>
          </g>
          <path d="M520,1120 L740,720 L800,720 L800,1120 Z" fill="#000000" fill-opacity="0.35"/>
        </svg>`;

      case 'fn-skyline-gold':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="sky-glow" cx="50%" cy="34%" r="42%">
              <stop offset="0%" stop-color="#f59e0b" stop-opacity="0.38"/>
              <stop offset="60%" stop-color="#92400e" stop-opacity="0.16"/>
              <stop offset="100%" stop-color="#050507" stop-opacity="0"/>
            </radialGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#sky-glow)"/>
          <g fill="#f59e0b" fill-opacity="0.14">
            <rect x="235" y="255" width="32" height="165"/>
            <rect x="274" y="220" width="38" height="200"/>
            <rect x="319" y="270" width="26" height="150"/>
            <rect x="352" y="238" width="44" height="182"/>
            <rect x="403" y="232" width="46" height="188"/>
            <rect x="456" y="265" width="30" height="155"/>
            <rect x="494" y="218" width="40" height="202"/>
            <rect x="541" y="258" width="28" height="162"/>
          </g>
          <rect x="210" y="420" width="380" height="580" fill="#1c150c" fill-opacity="0.36"/>
          <line x1="210" y1="420" x2="590" y2="420" stroke="#fbbf24" stroke-opacity="0.28" stroke-width="1.5"/>
        </svg>`;

      case 'ufc-331-pop':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <text x="400" y="340" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.14" letter-spacing="4">${wm}</text>
          <text x="400" y="545" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.11" letter-spacing="4">${wm}</text>
          <text x="400" y="750" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.11" letter-spacing="4">${wm}</text>
          <text x="400" y="955" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.12" letter-spacing="4">${wm}</text>
        </svg>`;

      case 'ufc-316-ember':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="ember-l" cx="5%" cy="32%" r="35%">
              <stop offset="0%" stop-color="#ef4444" stop-opacity="0.45"/>
              <stop offset="100%" stop-color="#ef4444" stop-opacity="0"/>
            </radialGradient>
            <radialGradient id="ember-r" cx="95%" cy="36%" r="35%">
              <stop offset="0%" stop-color="#ef4444" stop-opacity="0.45"/>
              <stop offset="100%" stop-color="#ef4444" stop-opacity="0"/>
            </radialGradient>
            <radialGradient id="ember-b" cx="50%" cy="88%" r="48%">
              <stop offset="0%" stop-color="#b91c1c" stop-opacity="0.32"/>
              <stop offset="100%" stop-color="#000000" stop-opacity="0"/>
            </radialGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#ember-l)"/>
          <rect width="800" height="1120" fill="url(#ember-r)"/>
          <rect width="800" height="1120" fill="url(#ember-b)"/>
          <g fill="#fca5a5" fill-opacity="0.35">
          </g>
        </svg>`;

      case 'octagon-gold':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <polygon points="${oct(400, 250, 220)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.24" stroke-width="2.5"/>
          <polygon points="${oct(400, 250, 180)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.14" stroke-width="1.2" stroke-dasharray="8 6"/>
          <polygon points="${oct(400, 760, 310)}" fill="none" stroke="var(--theme-secondary)" stroke-opacity="0.10" stroke-width="2"/>
          <text x="400" y="305" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="140" font-weight="900" font-style="italic" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.11" stroke-width="2">${wm}</text>
        </svg>`;

      case 'brazil-kinetic':
      default:
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <polygon points="-40,140 135,0 185,0 -40,240" fill="var(--theme-accent)" fill-opacity="0.22"/>
          <polygon points="-40,260 220,0 242,0 -40,300" fill="var(--theme-secondary)" fill-opacity="0.26"/>
          <polygon points="840,780 610,1120 675,1120 840,860" fill="var(--theme-accent)" fill-opacity="0.22"/>
          <polygon points="840,890 695,1120 725,1120 840,940" fill="var(--theme-secondary)" fill-opacity="0.28"/>
          <polygon points="${oct(400, 250, 210)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.16" stroke-width="2"/>
        </svg>`;
    }
  }

  private renderSingleLineSection(fights: PosterFight[], lang: 'pt' | 'en'): string {
    if (!fights.length) return '';
    const count = fights.length;
    const sizeClass = count >= 6 ? 'cols-6' : `cols-${count}`;
    return `<div class="adaptive-row ${sizeClass}" style="grid-template-columns: repeat(${count}, minmax(0, 1fr));">
      ${fights.map((f) => this.renderBout(f, lang)).join('')}
    </div>`;
  }

  private renderBout(f: PosterFight, lang: 'pt' | 'en'): string {
    const aPhoto = this.resolveImg(f.fighterA?.photoUrl, f.fighterA?.name);
    const bPhoto = this.resolveImg(f.fighterB?.photoUrl, f.fighterB?.name);
    const aLast = this.lastName(f.fighterA?.name);
    const bLast = this.lastName(f.fighterB?.name);
    const divText = f.titleFight
      ? (lang === 'en'
          ? (f.interimTitle ? `INTERIM TITLE · ${f.division || ''}` : `TITLE BOUT · ${f.division || ''}`)
          : (f.interimTitle ? `CINTURÃO INTERINO · ${f.division || ''}` : `PELO CINTURÃO · ${f.division || ''}`))
      : (f.division || (lang === 'en' ? 'CATCHWEIGHT' : 'PESO COMBINADO'));

    return `<div class="bout-card">
      <div class="photos">
        <div class="fighter-slot corner-a">
          <img src="${aPhoto}" alt="${this.esc(f.fighterA?.name || '')}" />
          ${this.renderRankBadge(f.fighterA)}
          ${this.renderFlag(f.fighterA?.nationality)}
        </div>
        <div class="fighter-slot corner-b">
          <img src="${bPhoto}" alt="${this.esc(f.fighterB?.name || '')}" />
          ${this.renderRankBadge(f.fighterB)}
          ${this.renderFlag(f.fighterB?.nationality)}
        </div>
      </div>
      <div class="bout-names">${this.esc(aLast)}<span class="x">x</span>${this.esc(bLast)}</div>
      <div class="bout-div ${f.titleFight ? 'title' : ''}">${this.esc(divText)}</div>
    </div>`;
  }

  private renderRankBadge(fighter: PosterFighter | undefined): string {
    if (!fighter) return '';
    if (fighter.champion) return `<span class="rank-tag champ">C</span>`;
    const candidates = [fighter.mediaRank, fighter.metaRank].filter((r): r is number => r != null && r > 0);
    if (!candidates.length) return '';
    const best = Math.min(...candidates);
    return `<span class="rank-tag">#${best}</span>`;
  }

  private renderFlag(nat?: string): string {
    const info = this.flags.resolve(nat);
    if (info.flagUrl) {
      return `<div class="flag-pill"><img src="${info.flagUrl}" alt="${info.code}" /></div>`;
    }
    return `<div class="flag-pill"><span class="flag-code">${info.code}</span></div>`;
  }

  private resolveImg(url?: string, name?: string): string {
    const origin = window.location.origin;
    if (this.photos.isMissing(url)) {
      const cached = name ? this.photos.cachedPhoto(name) : '';
      return cached || `${origin}/athlete-placeholder.svg`;
    }
    return this.photos.photo(url, name);
  }

  private lastName(full?: string): string {
    if (!full) return 'TBD';
    const parts = full.trim().split(/\s+/);
    return parts.length > 1 ? parts[parts.length - 1] : parts[0];
  }

  private formatPosterDate(iso: string | undefined, lang: 'pt' | 'en'): string {
    if (!iso) return lang === 'en' ? 'DATE TBD' : 'DATA A DEFINIR';
    const d = new Date(iso + 'T12:00:00');
    if (isNaN(d.getTime())) return iso;
    const months = lang === 'en'
      ? ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC']
      : ['JAN', 'FEV', 'MAR', 'ABR', 'MAI', 'JUN', 'JUL', 'AGO', 'SET', 'OUT', 'NOV', 'DEZ'];
    const days = lang === 'en'
      ? ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT']
      : ['DOM', 'SEG', 'TER', 'QUA', 'QUI', 'SEX', 'SÁB'];
    return `${String(d.getDate()).padStart(2, '0')} ${months[d.getMonth()]} ${days[d.getDay()]}`;
  }

  private boutRank(b: string): number {
    const order: Record<string, number> = {
      MAIN_EVENT: 0,
      CO_MAIN_EVENT: 1,
      MAIN_CARD: 2,
      PRELIMS: 3,
      EARLY_PRELIMS: 4,
    };
    return order[b] ?? 5;
  }

  private esc(s: string): string {
    return (s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
}
