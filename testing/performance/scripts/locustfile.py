"""Locust load testing script for SkillShare X PHP REST API (local/staging ONLY).
Run: locust -f testing/performance/scripts/locustfile.py --host http://localhost/skillsharex_backend
"""

from __future__ import annotations

import os
from urllib.parse import urlparse

from locust import HttpUser, between, task


class SkillShareXLearner(HttpUser):
    wait_time = between(1.0, 3.0)

    def on_start(self):
        host = (urlparse(self.host or "").hostname or "").lower()
        allow = os.getenv("ALLOW_NON_LOCAL_TARGET", "false").lower() == "true"
        if host not in ("localhost", "127.0.0.1", "::1") and not allow:
            raise RuntimeError(f"SAFETY STOP: Refusing non-local target host '{host}'.")

    @task(3)
    def view_online_mentors(self):
        self.client.get("/api/dashboard/online_mentors.php", name="GET online_mentors")

    @task(3)
    def view_available_courses(self):
        self.client.get("/api/dashboard/available_courses.php", name="GET available_courses")

    @task(2)
    def browse_mentors(self):
        self.client.get("/api/mentors/get_mentors_list.php?sort=rating", name="GET mentors_list")

    @task(3)
    def browse_community_feed(self):
        self.client.get("/api/community/feed.php?user_id=0&limit=20&offset=0", name="GET community_feed")

    @task(1)
    def view_sessions(self):
        self.client.get("/api/sessions/get_sessions.php", name="GET sessions")
