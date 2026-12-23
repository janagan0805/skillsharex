import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export const AboutAppPage: React.FC = () => (
  <div className="mx-auto max-w-2xl space-y-6">
    <Link to="/settings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
      <ArrowLeft className="h-4 w-4" /> Back to Settings
    </Link>

    <div className="card flex items-center gap-4 p-6">
      <img src="/logo.jpg" alt="SkillShareX" className="h-14 w-14 rounded-2xl object-cover shadow-sm" />
      <div>
        <h1 className="text-2xl font-extrabold text-app-fg">About SkillShareX</h1>
        <p className="text-sm text-app-muted">Free peer-to-peer skill-sharing & collaboration platform</p>
      </div>
    </div>

    <div className="card space-y-2 p-6">
      <h2 className="text-base font-bold text-primary">Main Objectives</h2>
      <ul className="list-inside list-disc space-y-1 text-sm text-app-fg">
        <li>Connect learners directly with peer mentors at no cost.</li>
        <li>Simplify discovering skills, mentors, and collaborative learning.</li>
        <li>Track real, mentor-verified learning progress and roadmaps.</li>
        <li>Foster a supportive community for discussions, feedback, and shared growth.</li>
      </ul>
    </div>

    <div className="card space-y-2 p-6">
      <h2 className="text-base font-bold text-primary">Personal AI Learning Assistant</h2>
      <p className="text-sm leading-relaxed text-app-fg">
        SkillShareX includes a <strong>Personal AI Learning Assistant</strong>, an LLM-powered learning assistant designed to complement the platform&apos;s collaborative ecosystem:
      </p>
      <ul className="list-inside list-disc space-y-1 text-sm text-app-fg">
        <li>Helps users clarify learning doubts quickly and clearly.</li>
        <li>Provides learning guidance tailored to their courses and progress.</li>
        <li>Helps users explore skills and discover relevant mentors.</li>
        <li>Supports the free peer-to-peer learning experience.</li>
      </ul>
    </div>

    <div className="card space-y-2 p-6">
      <h2 className="text-base font-bold text-primary">Platform Architecture</h2>
      <ul className="list-inside list-disc space-y-1 text-sm text-app-fg">
        <li><strong>Web Frontend:</strong> React.js, Vite, TypeScript, Tailwind CSS, React Router DOM, Axios, Lucide React</li>
        <li><strong>Android App:</strong> Kotlin &amp; Jetpack Compose (Material 3)</li>
        <li><strong>Backend:</strong> Shared PHP REST APIs (XAMPP / Apache)</li>
        <li><strong>Database:</strong> Shared MySQL Database</li>
        <li><strong>Personal AI Learning Assistant:</strong> LLM-powered learning assistant (server-side)</li>
      </ul>
    </div>
  </div>
);
