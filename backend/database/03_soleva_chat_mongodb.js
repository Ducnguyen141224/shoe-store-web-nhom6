// Run from the repository root: mongosh --file backend/database/03_soleva_chat_mongodb.js
// Set MONGODB_URI for a different server/database. This script does not delete data.
const chatDb = connect(process.env.MONGODB_URI || "mongodb://127.0.0.1:27017/soleva_chat");
chatDb.chat_conversations.createIndex({ userId: 1, updatedAt: -1, _id: -1 });
chatDb.chat_messages.createIndex({ userId: 1, conversationId: 1, sequence: -1 });
print("Chat history indexes ready in " + chatDb.getName() + ". No TTL indexes were created.");
