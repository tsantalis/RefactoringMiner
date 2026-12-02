"""Backend settings, read from environment variables and ``backend/.env``.

Secrets such as the OpenRouter API key, the GitHub App's webhook secret and its private key
only ever come from the environment or local files. They must never be hard-coded or
committed: ``.env`` and ``*.pem`` are gitignored, and ``.env.example`` documents them.
"""

# AI contribution: 50%

from functools import lru_cache
from math import ceil
from pathlib import Path
from typing import Annotated, Literal

from pydantic import AliasChoices, Field, SecretStr, ValidationInfo, field_validator
from pydantic_settings import BaseSettings, NoDecode, SettingsConfigDict

from app.providers.base import ReasoningEffort

# The model hosts NikolAI can call (ADR 0003), in the names LLM_HOSTS uses.
LLMHost = Literal["groq", "openrouter"]
# Agents that ask Groq's smaller model by default, to spread calls over two per-model
# limits: the title review ("stub"), the Semgrep explanation and the refactoring report's
# AI parts. Every other agent asks GROQ_MODEL.
_GROQ_SMALL_MODEL = "openai/gpt-oss-20b"
DEFAULT_GROQ_AGENT_MODELS: dict[str, str] = {
    agent: _GROQ_SMALL_MODEL
    for agent in ("stub", "static-findings", "design-changes", "ai-refactorings")
}

# The backend/ folder, so `.env` is found whichever directory the app is started from.
BACKEND_DIR = Path(__file__).resolve().parents[2]


class ConfigurationError(RuntimeError):
    """A setting the backend needs is missing, for example the GitHub App's private key."""


def _is_blank(value: SecretStr | str | None) -> bool:
    plain = value.get_secret_value() if isinstance(value, SecretStr) else value
    return not (plain or "").strip()


class Settings(BaseSettings):
    """Typed backend configuration. Each field can be set by the env var of the same name."""

    model_config = SettingsConfigDict(
        env_file=BACKEND_DIR / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
        # Fields with two env names (e.g. APP_ID or GITHUB_APP_ID) still accept their field
        # name in code, which also lets mypy type-check Settings(...) calls.
        validate_by_name=True,
    )

    # Compose sets DATABASE_URL when a PostgreSQL instance is attached. None means "no
    # database configured", in which case /health/ready reports "not_configured".
    database_url: SecretStr | None = None
    review_max_attempts: int = Field(default=3, ge=1, le=10)
    review_retry_delay_seconds: float = Field(default=60, ge=0)
    review_poll_seconds: float = Field(default=15, gt=0)
    review_job_timeout_seconds: float = Field(default=900, gt=0)
    # How often the burndown worker checks whether today's snapshot is recorded yet (#254).
    burndown_poll_seconds: float = Field(default=3600, gt=0)

    # ---- Model hosts (ADR 0003) ---------------------------------------------------------
    # Hosts are asked in this order; one without an API key is skipped, and the next host is
    # asked when one still fails after its retries. Groq is the main host: OpenRouter's free
    # models allow about 50 requests a day and were rate-limited back to back in testing, so
    # it is the fallback. Set LLM_HOSTS to a comma-separated list, e.g. "groq,openrouter".
    llm_hosts: Annotated[list[LLMHost], NoDecode] = ["groq", "openrouter"]

    # Groq: free, no card, doesn't train on API data. Free limits per model: 30 requests and
    # 8,000 tokens a minute, 1,000 requests and 200,000 tokens a day (2026-11-12). It counts
    # the tokens a call uses, not its max_tokens.
    groq_api_key: SecretStr | None = None
    groq_base_url: str = "https://api.groq.com/openai/v1"
    groq_model: str = "openai/gpt-oss-120b"
    # The model each agent asks on Groq, as "agent=model" pairs separated by commas, e.g.
    # "stub=openai/gpt-oss-20b,design-changes=openai/gpt-oss-20b". Agents not listed ask
    # GROQ_MODEL. Each model has its own limits, so spreading agents raises the total.
    groq_agent_models: Annotated[dict[str, str], NoDecode] = DEFAULT_GROQ_AGENT_MODELS
    # Reasoning stays on: with it off, the fix check missed every fix in testing (ADR 0003).
    # gpt-oss on Groq accepts only low, medium or high.
    groq_reasoning_effort: Literal["low", "medium", "high"] | None = "low"
    groq_timeout_seconds: float = Field(default=60.0, gt=0)
    groq_max_retries: int = Field(default=2, ge=0, le=5)

    # OpenRouter: the fallback host.
    openrouter_api_key: SecretStr | None = None
    openrouter_base_url: str = "https://openrouter.ai/api/v1"
    # Free ($0) coding model whose host does not train on prompts, chosen 2026-10-05: the
    # free Qwen3.8 27B was dropped, and the free Gemma 4 models share a quota that is often
    # used up. Paid alternatives, switched with OPENROUTER_MODEL: "qwen/qwen3.8-27b"
    # (stronger coder) or "anthropic/claude-haiku-4.5".
    openrouter_model: str = "cohere/north-mini-code:free"
    # Backup models on OpenRouter, tried in this order when its main model still fails after
    # its retries (rate limit, removed, or down). Set OPENROUTER_FALLBACK_MODELS to a
    # comma-separated list, e.g. "a/model:free,b/model:free"; empty means none. Blanks and
    # repeats are dropped, and so is the main model if it is listed. None by default: the
    # previous backup, xingchen-agi/xing4.0-29b-a4b:free, was removed from OpenRouter in
    # November 2026, and Groq (above) is now the main host. Check any model you add with a
    # real PR diff, and that its host is allowed by OPENROUTER_DATA_COLLECTION below.
    openrouter_fallback_models: Annotated[list[str], NoDecode] = []
    # Off because North Mini Code's reasoning at temperature 0 can repeat itself until it uses
    # all of max_tokens (4 of 7 calls in the evaluation, #65), and "low" did not stop that.
    # Evaluate a model before changing this: wiki, Code Review Checklist, Results.
    openrouter_reasoning_effort: ReasoningEffort | None = "none"
    # Reasoning effort for the backup models only; the main model keeps the setting above.
    # Set OPENROUTER_FALLBACK_REASONING_EFFORT (none | minimal | low | medium | high | xhigh |
    # max) in .env or the host's variables. Backups run after the main model has already
    # failed, so "none" keeps them fast (Xing4.0: ~8 s instead of ~67 s with its default
    # thinking).
    openrouter_fallback_reasoning_effort: ReasoningEffort | None = "none"
    # Reasoning models can think for a while before answering, hence a generous timeout.
    openrouter_timeout_seconds: float = Field(default=120.0, gt=0)
    openrouter_max_retries: int = Field(default=2, ge=0, le=5)
    # "deny" only routes to providers that do not train on prompts (student code). Whether
    # they keep prompts is OpenRouter's separate Zero Data Retention setting.
    openrouter_data_collection: Literal["allow", "deny"] = "deny"
    # Optional attribution headers that label NikolAI's traffic on openrouter.ai.
    openrouter_app_url: str = "https://github.com/Pogut/NikolAI"
    openrouter_app_title: str = "NikolAI"

    # ---- Refactoring report (US-8, US-17) -----------------------------------------------
    # The file extensions of the languages RefactoringMiner analyses (Java, Python, Kotlin,
    # TypeScript, JavaScript). Changed code files with any other extension go to the AI
    # refactoring agent instead. Set REFACTORINGMINER_EXTENSIONS to a comma-separated list.
    refactoringminer_extensions: Annotated[list[str], NoDecode] = [
        ".java",
        ".py",
        ".kt",
        ".kts",
        ".ts",
        ".tsx",
        ".mts",
        ".cts",
        ".js",
        ".jsx",
        ".mjs",
        ".cjs",
    ]

    # ---- GitHub App (US-2) --------------------------------------------------------------
    # All optional, so the app and the tests start without them. The names match Team Alpha's
    # deployment (APP_ID, WEBHOOK_SECRET); the GITHUB_-prefixed names work too.
    github_app_id: str | None = Field(
        default=None, validation_alias=AliasChoices("GITHUB_APP_ID", "APP_ID")
    )
    github_webhook_secret: SecretStr | None = Field(
        default=None, validation_alias=AliasChoices("GITHUB_WEBHOOK_SECRET", "WEBHOOK_SECRET")
    )
    # Hosts such as Railway pass the PEM key in one env var (GITHUB_PRIVATE_KEY) with literal
    # "\n" for its line breaks. Locally the key usually lives in a file instead.
    github_private_key: SecretStr | None = None
    github_private_key_path: Path = BACKEND_DIR / "private-key.pem"
    # Where the webhook keeps its Markdown log of each PR (Team Alpha's US-2 behaviour). The
    # Docker image sets /srv/pr-logs. Logs older than the retention are deleted as new ones come.
    pr_log_dir: Path = BACKEND_DIR / "logs"
    pr_log_retention_days: int = Field(default=30, ge=1)

    # ---- Sign-in (US-11, ADR 0001) -------------------------------------------------------
    # The client ID and secret come from the GitHub App's settings page.
    github_client_id: str | None = None
    github_client_secret: SecretStr | None = None
    # Signs the short-lived OAuth state cookie. Generate with `openssl rand -hex 32`.
    session_secret: SecretStr | None = None
    # Comma-separated origins allowed to send cookie-authenticated writes.
    allowed_origins: Annotated[list[str], NoDecode] = []

    # Production servers set NIKOLAI_ENV=production, which makes the checks below enforce
    # that every required setting is present before startup.
    nikolai_env: Literal["development", "production"] = "development"

    @field_validator("openrouter_fallback_models", mode="before")
    @classmethod
    def _parse_fallback_models(cls, value: object, info: ValidationInfo) -> object:
        """Accept ``"a,b"`` or a list; trim, drop blanks and repeats, and drop the main model."""
        if isinstance(value, str):
            value = value.split(",")
        if not isinstance(value, (list, tuple)):
            return value
        main_model = info.data.get("openrouter_model")
        models: list[str] = []
        for item in value:
            name = str(item).strip()
            if name and name != main_model and name not in models:
                models.append(name)
        return models

    @field_validator("llm_hosts", mode="before")
    @classmethod
    def _parse_hosts(cls, value: object) -> object:
        """Accept ``"groq,openrouter"`` or a list: trimmed, lowercase, blanks and repeats
        dropped. Pydantic then rejects a name that isn't a known host."""
        if isinstance(value, str):
            value = value.split(",")
        if not isinstance(value, (list, tuple)):
            return value
        names = (str(item).strip().lower() for item in value)
        return list(dict.fromkeys(name for name in names if name))

    @field_validator("groq_agent_models", mode="before")
    @classmethod
    def _parse_agent_models(cls, value: object) -> object:
        """Accept ``"agent=model,agent=model"`` or a mapping; blank pairs are dropped."""
        if not isinstance(value, str):
            return value
        pairs = (item.split("=", 1) for item in value.split(",") if item.strip())
        try:
            return {agent.strip(): model.strip() for agent, model in pairs}
        except ValueError:
            raise ValueError("GROQ_AGENT_MODELS must be agent=model pairs") from None

    def host_api_keys(self) -> dict[LLMHost, SecretStr | None]:
        """Each host in ``llm_hosts`` with its API key, in order."""
        keys: dict[LLMHost, SecretStr | None] = {
            "groq": self.groq_api_key,
            "openrouter": self.openrouter_api_key,
        }
        return {host: keys[host] for host in self.llm_hosts}

    @field_validator("refactoringminer_extensions", mode="before")
    @classmethod
    def _parse_extensions(cls, value: object) -> object:
        """Accept ``".java,go"`` or a list: lowercase, with a leading dot, blanks and repeats
        dropped."""
        if isinstance(value, str):
            value = value.split(",")
        if not isinstance(value, (list, tuple)):
            return value
        names = (str(item).strip().lower().lstrip(".") for item in value)
        return list(dict.fromkeys(f".{name}" for name in names if name))

    @field_validator("allowed_origins", mode="before")
    @classmethod
    def _parse_allowed_origins(cls, value: object) -> object:
        """Accept ``"a,b"`` or a list; browsers send origins with no trailing slash."""
        if isinstance(value, str):
            value = value.split(",")
        if not isinstance(value, (list, tuple)):
            return value
        origins = (str(item).strip().rstrip("/") for item in value)
        return [origin for origin in origins if origin]

    @field_validator("github_private_key", mode="before")
    @classmethod
    def _restore_key_line_breaks(cls, value: object) -> object:
        """Turn the literal ``\\n`` sequences of a one-line PEM key back into line breaks."""
        if isinstance(value, str):
            return value.replace("\\n", "\n")
        return value

    def read_github_private_key(self) -> str:
        """Return the GitHub App's private key: ``GITHUB_PRIVATE_KEY`` first, then the file.

        Raises:
            ConfigurationError: if neither holds a key.
        """
        if self.github_private_key is not None:
            key = self.github_private_key.get_secret_value()
            if key.strip():
                return key
        try:
            key = self.github_private_key_path.read_text(encoding="utf-8")
        except OSError, UnicodeError:
            raise ConfigurationError(
                "No readable GitHub App private key: set GITHUB_PRIVATE_KEY or save a "
                f"readable key as {self.github_private_key_path}"
            ) from None
        if not key.strip():
            raise ConfigurationError(
                "The GitHub App private key is empty: set GITHUB_PRIVATE_KEY or save the key "
                f"as {self.github_private_key_path}"
            )
        return key

    def missing_required_settings(self) -> list[str]:
        """Return the production settings that are missing or blank, in a stable order.

        ``GITHUB_PRIVATE_KEY`` counts as present when the env/secret is non-blank *or* the
        key file is readable and non-blank, mirroring ``read_github_private_key``'s fallback.
        """
        missing: list[str] = []
        host_keys = self.host_api_keys()
        if all(_is_blank(key) for key in host_keys.values()):
            # Any one host is enough: the factory skips the hosts without a key.
            missing.append(" or ".join(f"{host.upper()}_API_KEY" for host in host_keys))
        required: dict[str, SecretStr | str | None] = {
            "DATABASE_URL": self.database_url,
            "APP_ID": self.github_app_id,
            "WEBHOOK_SECRET": self.github_webhook_secret,
        }
        missing += [name for name, value in required.items() if _is_blank(value)]

        try:
            self.read_github_private_key()
        except ConfigurationError:
            missing.append("GITHUB_PRIVATE_KEY")

        sign_in: dict[str, SecretStr | str | None] = {
            "GITHUB_CLIENT_ID": self.github_client_id,
            "GITHUB_CLIENT_SECRET": self.github_client_secret,
            "SESSION_SECRET": self.session_secret,
        }
        missing += [name for name, value in sign_in.items() if _is_blank(value)]
        if not self.allowed_origins:
            missing.append("ALLOWED_ORIGINS")
        return missing

    def require_production_ready(self) -> None:
        """Raise if production settings are missing; a no-op outside production."""
        if self.nikolai_env != "production":
            return
        missing = self.missing_required_settings()
        if missing:
            raise ConfigurationError(
                "Production startup aborted: missing or blank settings: " + ", ".join(missing)
            )

    @property
    def model_call_budget_seconds(self) -> float:
        """Longest a chain call may take before it is safe to call its worker lost.

        Every host may be tried in turn (app.providers.chain), each with its own retries.
        The wait for a call slot is on top of that and has no bound of its own, so the
        chain's budget is doubled. Both the story check and a planning round derive their
        stale limit from this one value.
        """
        budget = self.groq_timeout_seconds * (self.groq_max_retries + 1)
        budget += self.openrouter_timeout_seconds * (self.openrouter_max_retries + 1)
        return budget * 2

    @property
    def planning_round_stale_seconds(self) -> int:
        """A planning round still running past the model budget was interrupted."""
        return ceil(self.model_call_budget_seconds)

    @property
    def story_check_stale_minutes(self) -> int:
        """How long a story check may run before its worker is considered lost.

        A live run reported as lost would let a second model call start on the same story.
        """
        return ceil(self.model_call_budget_seconds / 60)


@lru_cache
def get_settings() -> Settings:
    """Return the process-wide settings (cached, and ready to use as a FastAPI dependency)."""
    return Settings()
