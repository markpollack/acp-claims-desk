/**
 * The core's refusals. Each application maps them to the same HTTP status and body (see the HTTP contract):
 * {@link com.example.claimsdesk.core.error.NotFoundException} 404, {@link com.example.claimsdesk.core.error.ForbiddenException}
 * 403, {@link com.example.claimsdesk.core.error.BadRequestException} 400, and {@link IllegalArgumentException} 400 with its
 * message as the body where the contract says so.
 */
package com.example.claimsdesk.core.error;
