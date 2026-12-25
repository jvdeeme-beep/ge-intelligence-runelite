# GE Intelligence

Follows your Grand Exchange flips on [GE Intelligence](https://ge-intelligence.vercel.app) while you play.

- An item we recommended shows up in your running flips as soon as you place the buy offer.
- When it is bought, you see the price to sell it for, in the game and on Discord if you turned that on.
- When it is sold, your profit after tax is saved.

The side panel shows your running flips with the ones that need you first, and your profit of today.
- When the price of a running flip crashes, or when you need to change your price, you get an alert in the game.
- While you make an offer for a flip, you see the amount and the price. You type them yourself.

The plugin only looks at your Grand Exchange offers. It never clicks, types or changes anything in the game.

## How to start

1. Log in on [your account page](https://ge-intelligence.vercel.app/account?runelite) and get a link code.
2. Open the settings of this plugin and turn on **Connect to GE Intelligence**.
3. Paste the code in **Link code**.

By default only items that GE Intelligence recommended are followed, so buying food for yourself does not show up.
Turn on **Follow every buy offer** to follow your own flips too.

## What is sent

Nothing, until you turn on **Connect to GE Intelligence**. After that, the plugin sends to
ge-intelligence.vercel.app:

- your Grand Exchange offers: slot, item, amount, price and progress;
- when your day started, for your profit of today;
- the item in a buy offer that you open, to show its price;
- a fingerprint that keeps your characters apart. It is not your character name.

As with every website, the server can see your IP address. Your RuneScape login is never read or sent. You can break
the link at any moment on your account page. The plugin does nothing on Leagues, Deadman and other special worlds.
