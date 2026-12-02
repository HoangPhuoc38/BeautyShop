"use strict";

const configuredApiBase = document.querySelector('meta[name="beautyshop-api-base"]')?.content?.trim();
const isLocalLiveServer = ["localhost", "127.0.0.1"].includes(window.location.hostname)
    && window.location.port === "5500";

window.BEAUTYSHOP_API_BASE = configuredApiBase
    || (isLocalLiveServer ? "http://127.0.0.1:8080" : window.location.origin);
