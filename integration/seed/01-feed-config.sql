-- Die per Migration eingespielten Feeds zeigen auf externe Hosts. Fuer Integrationstests muessen alle URLs
-- auf den WireMock-Container (Host-Port 18089) zeigen, damit keine ausgehenden Verbindungen entstehen.
UPDATE it_news.feed_config
SET url = 'http://localhost:18089/rss/' || id || '.xml';
