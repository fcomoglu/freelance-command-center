/**
 * Claude behind a port: other modules ask for a structured answer to a prompt; this module calls the model with the
 * configured model and effort, and records the tokens every call used.
 */
@org.springframework.modulith.ApplicationModule(displayName = "AI")
package com.freelancecommandcenter.ai;
