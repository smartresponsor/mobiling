function isRecord(value: unknown): value is Record<string, unknown> {
  return null !== value && "object" === typeof value && !Array.isArray(value);
}

function stringValue(value: unknown): string | null {
  if ("string" === typeof value && "" !== value.trim()) return value.trim();
  if ("number" === typeof value && Number.isFinite(value)) return String(value);
  return null;
}

function integerValue(value: unknown, fallback = 0): number {
  if ("number" === typeof value && Number.isFinite(value)) return Math.max(0, Math.round(value));
  if ("string" === typeof value && "" !== value.trim()) {
    const numeric = Number(value.trim());
    return Number.isFinite(numeric) ? Math.max(0, Math.round(numeric)) : fallback;
  }
  return fallback;
}

function recordValue(value: unknown): Record<string, unknown> {
  return isRecord(value) ? value : {};
}

function cartPayload(body: unknown): Record<string, unknown> {
  if (!isRecord(body)) return {};
  const root = isRecord(body.data) ? body.data : body;
  if (isRecord(root.summary)) return root.summary;
  if (isRecord(root.slots) && isRecord(root.slots.summary)) return root.slots.summary;
  return root;
}

function normalizeCartItem(value: unknown, fallbackCurrencyCode: string): Record<string, unknown> {
  const item = recordValue(value);
  const quantity = Math.max(1, integerValue(item.quantity, 1));
  const unitPriceMinor = integerValue(item.unitPriceMinor ?? item.unitPrice ?? item.priceMinor, 0);

  return {
    itemId: stringValue(item.itemId ?? item.id) ?? "",
    offerReference: stringValue(item.offerReference ?? item.offerId ?? item.productId) ?? "",
    title: stringValue(item.title ?? item.titleSnapshot ?? item.name) ?? "Cart item",
    unitPriceMinor,
    currencyCode: stringValue(item.currencyCode ?? item.currency) ?? fallbackCurrencyCode,
    quantity,
    lineTotalMinor: integerValue(item.lineTotalMinor ?? item.totalMinor, unitPriceMinor * quantity),
    metadata: recordValue(item.metadata),
  };
}

export function normalizeCart(body: unknown): Record<string, unknown> {
  const root = cartPayload(body);
  const currencyCode = stringValue(root.currencyCode ?? root.currency) ?? "USD";
  const items = Array.isArray(root.items) ? root.items.map((item) => normalizeCartItem(item, currencyCode)) : [];
  const subtotalMinor = integerValue(
    root.subtotalMinor ?? root.subtotal,
    items.reduce((sum, item) => sum + integerValue(item.lineTotalMinor), 0),
  );

  return {
    cartId: stringValue(root.cartId ?? root.id),
    cartToken: stringValue(root.cartToken ?? root.token) ?? "cart-unavailable",
    ownerReference: stringValue(root.ownerReference ?? root.ownerId),
    status: stringValue(root.status) ?? "active",
    currencyCode,
    itemCount: integerValue(root.itemCount, items.length),
    subtotalMinor,
    totalMinor: integerValue(root.totalMinor ?? root.total, subtotalMinor),
    items,
    expiresAt: stringValue(root.expiresAt),
    updatedAt: stringValue(root.updatedAt),
    payload: root,
  };
}

export function normalizeCartError(body: unknown): { code: string; message: string; fieldErrors?: Record<string, string[]> } {
  if (isRecord(body) && "string" === typeof body.code && "string" === typeof body.message) {
    const fieldErrors = isRecord(body.fieldErrors)
      ? Object.fromEntries(
          Object.entries(body.fieldErrors).flatMap(([field, messages]) =>
            Array.isArray(messages)
              ? [[field, messages.filter((message): message is string => "string" === typeof message && "" !== message.trim())]]
              : [],
          ),
        )
      : undefined;

    return {
      code: body.code,
      message: body.message,
      ...(fieldErrors && 0 < Object.keys(fieldErrors).length ? { fieldErrors } : {}),
    };
  }

  if (isRecord(body) && "string" === typeof body.error) {
    return { code: body.error, message: body.error.replace(/_/g, " ") };
  }

  return { code: "carting_api_error", message: "Carting API returned an unexpected response." };
}

export function normalizeCheckoutHandoff(body: unknown, fallbackCartToken: string | null): Record<string, unknown> {
  const root = cartPayload(body);

  return {
    cartId: stringValue(root.cartId ?? root.id),
    cartToken: stringValue(root.cartToken ?? root.token) ?? fallbackCartToken ?? "cart-unavailable",
    handoffId: stringValue(root.handoffId ?? root.handoffReference ?? root.id) ?? "handoff-unavailable",
    checkoutUrl: stringValue(root.checkoutUrl ?? root.url),
    status: stringValue(root.status) ?? "prepared",
    expiresAt: stringValue(root.expiresAt),
    payload: root,
  };
}
