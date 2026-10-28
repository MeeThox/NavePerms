// Optional mongosh setup. Collections/indexes are also created automatically by the plugin.
use minecraft;
db.friends_players.createIndex({ uuid: 1 }, { unique: true });
db.friends_players.createIndex({ username: 1 });
db.friends_links.createIndex({ player_uuid: 1, friend_uuid: 1 }, { unique: true });
db.friends_links.createIndex({ friend_uuid: 1 });
db.friends_requests.createIndex({ sender_uuid: 1, target_uuid: 1 }, { unique: true });
db.friends_blocks.createIndex({ player_uuid: 1, blocked_uuid: 1 }, { unique: true });
