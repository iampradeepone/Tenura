# Tap-to-pay page

**Tenura · WhatsApp payment reminders**

[Host the page](#host-it-free-on-github-pages-about-5-minutes) · [Test on Android](#try-it) · [Tenura README](../README.md)

WhatsApp only makes `https://` links tappable, never `upi://`. This one static page bridges the two: a reminder
links to it with the payee, amount and note in the address, and the page opens the tenant's UPI app (GPay,
PhonePe, Paytm…) with everything filled in. It has no server, stores nothing and loads nothing else.

## Host it free on GitHub Pages (about 5 minutes)

### Publish the page

1. On GitHub, create a public repository named **tenura-pay**.
2. Upload [`index.html`](index.html) from this folder to it.
3. **Settings › Pages:** Source **Deploy from a branch**, branch **main**, folder **/ (root)**, **Save**.
4. After a minute the page is at `https://<your-github-name>.github.io/tenura-pay/`.

### Connect Tenura

In the Tenura project's [`gradle.properties`](../gradle.properties), set the page address and rebuild the app.

```properties
tenura.payLinkBase=https://<your-github-name>.github.io/tenura-pay/
```

Netlify, Cloudflare Pages or your own domain (for example `https://pay.tenura.app/`) work the same way; only the
address changes.

> [!NOTE]
> While `tenura.payLinkBase` is empty, reminders show the UPI ID only.

## Try it

Open this example on an Android phone. Your UPI app should open with **₹1.00** filled in.

```text
https://<your-github-name>.github.io/tenura-pay/?pa=yourid@okhdfcbank&pn=Test&am=1.00&tn=Test
```
